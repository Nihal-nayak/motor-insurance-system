"""
Roboflow External AI Provider for Vehicle Damage Detection and Hosted Workflows.

Integrates with Roboflow's Serverless Workflow API via inference-sdk:
- Workspace: nihalps-workspace (ROBOFLOW_WORKSPACE)
- Workflow ID: general-segmentation-api-2 (ROBOFLOW_WORKFLOW_ID)
- API URL: https://serverless.roboflow.com (ROBOFLOW_API_URL)
- Authentication: Header-based private API key

PREDICTION NORMALIZATION RULES:
1. Accepts ALL damage and component classes returned by the workflow, including:
  - Bonnet-Damage
  - Doorouter-Damage
  - Fender-Damage
  - Front-Bumper-Damage
  - Front-Windscreen-Damage
  - dent, scratch, crack, etc., and any other classes returned.
2. Preserves bounding boxes, confidence scores, and raw class labels.
3. If segmentation polygon points are present, derives exact enclosing bounds
   without fabricating data and notes segmentation in the description.
4. If an annotated visualization output is returned by the workflow, records its
   reference in metadata without downloading heavy images.
5. Disables automatic retry loops (workflow_run_retries_enabled=False) so errors
   fail fast and report the exact HTTP status/error.
6. Secrets are sourced strictly from environment variables or .env. Never hardcoded.
"""

import base64
import logging
import os
import tempfile
from typing import Any, Dict, List, Optional, Tuple

from app.schemas.assessment import BoundingBox, DetectedComponent, DetectedDamage

logger = logging.getLogger(__name__)


def _format_class_name(raw_class: str) -> str:
    """Clean up class name representation while preserving original identity."""
    return raw_class.strip()


def _generate_description(class_name: str, has_polygon: bool = False) -> str:
    """Generate a clean human-readable damage description for adjusters."""
    clean_name = class_name.replace("-", " ").replace("_", " ").title()
    desc = f"Vehicle damage localized: {clean_name}"
    if has_polygon:
        desc += " (instance segmentation polygon)"
    return desc


def _parse_classes_parameter(raw_classes: str) -> List[str]:
    """Convert comma-separated class names into a clean list of non-empty strings."""
    if not raw_classes:
        return []
    return [item.strip() for item in raw_classes.split(",") if item.strip()]


class RoboflowProvider:
    """
    Integrates with Roboflow Hosted Workflows (general-segmentation-api-2)
    using the official inference-sdk with fast, non-retrying execution.
    """

    def __init__(self):
        from app.config import settings

        self._api_key: str = (
            os.environ.get("ROBOFLOW_API_KEY", "") or settings.roboflow_api_key
        ).strip()
        self._workspace: str = (
            os.environ.get("ROBOFLOW_WORKSPACE", "") or settings.roboflow_workspace
        ).strip()
        self._workflow_id: str = (
            os.environ.get("ROBOFLOW_WORKFLOW_ID", "") or settings.roboflow_workflow_id
        ).strip()
        self._api_url: str = (
            os.environ.get("ROBOFLOW_API_URL", "")
            or settings.roboflow_api_url
            or "https://serverless.roboflow.com"
        ).strip().rstrip("/")
        self._image_input_name: str = (
            os.environ.get("ROBOFLOW_IMAGE_INPUT_NAME", "")
            or settings.roboflow_image_input_name
            or "image"
        ).strip()
        self._classes_raw: str = (
            os.environ.get("ROBOFLOW_CLASSES", "")
            or settings.roboflow_classes
            or "dent, scratch, crack, broken light, flat tire"
        ).strip()
        self._use_cache: bool = settings.roboflow_use_cache
        self._model_id: str = (
            os.environ.get("ROBOFLOW_MODEL_ID", "") or settings.roboflow_model_id
        ).strip()
        self._timeout: int = int(
            os.environ.get("ROBOFLOW_TIMEOUT", "") or settings.roboflow_timeout
        )
        self._confidence_threshold: float = float(
            os.environ.get("ROBOFLOW_CONFIDENCE", "") or settings.roboflow_confidence
        )

    @property
    def is_configured(self) -> bool:
        """Configured if API key is present and target workflow/model is specified."""
        has_key = bool(self._api_key)
        has_target = bool(self._workflow_id and self._workspace) or bool(self._model_id)
        return has_key and has_target

    @property
    def is_workflow(self) -> bool:
        """Whether configured to run a serverless workflow."""
        return bool(self._workspace) and bool(self._workflow_id)

    @property
    def provider_name(self) -> str:
        return "roboflow"

    @property
    def model_name(self) -> str:
        if not self.is_configured:
            return "roboflow/unconfigured"
        if self.is_workflow:
            return f"roboflow-workflow/{self._workspace}/{self._workflow_id}"
        if self._model_id:
            return f"roboflow-model/{self._model_id}"
        return "roboflow/unconfigured"

    def detect_damage(
        self,
        image_bytes: bytes,
        image_width: int,
        image_height: int,
    ) -> Tuple[List[DetectedDamage], List[DetectedComponent], float, Dict[str, Any]]:
        """
        Execute Roboflow inference (via Hosted Workflow or Direct Model) on an image.

        Returns:
            Tuple of:
- detected_damages: all valid damage detections from the workflow
- detected_components: component DTOs for Spring Boot persistence
- top_confidence: float top confidence score (0.0 if no detections)
- metadata: dict containing raw workflow outputs, visualization references, etc.
        """
        if not self.is_configured:
            raise RoboflowError(
                "Roboflow provider is not configured. Set ROBOFLOW_API_KEY and "
                "ROBOFLOW_WORKFLOW_ID (e.g. general-segmentation-api-2)."
            )

        if self.is_workflow:
            return self._run_workflow_inference(image_bytes, image_width, image_height)
        else:
            return self._run_direct_model_inference(image_bytes, image_width, image_height)

    def _run_workflow_inference(
        self,
        image_bytes: bytes,
        image_width: int,
        image_height: int,
    ) -> Tuple[List[DetectedDamage], List[DetectedComponent], float, Dict[str, Any]]:
        """
        Execute Roboflow Workflow general-segmentation-api-2 via inference_sdk
        with retries disabled to fail fast and report accurate diagnostics.
        """
        classes_list = _parse_classes_parameter(self._classes_raw)
        logger.info(
            "Invoking Roboflow workflow '%s/%s' on %dx%d image (%d bytes) with classes=%s",
            self._workspace,
            self._workflow_id,
            image_width,
            image_height,
            len(image_bytes),
            classes_list,
        )

        raw_result = None

        # Primary: Official inference-sdk
        try:
            from inference_sdk import InferenceConfiguration, InferenceHTTPClient

            # Configure client with header auth and disabled retry loops
            config = InferenceConfiguration(
                api_key_transport="header",
                workflow_run_retries_enabled=False,  # Never hang in a retry loop!
            )
            client = InferenceHTTPClient(
                api_url=self._api_url,
                api_key=self._api_key,
            ).configure(config)

            # Write temporary image file for SDK
            with tempfile.NamedTemporaryFile(suffix=".jpg", delete=False) as tmp_img:
                tmp_img.write(image_bytes)
                tmp_img_path = tmp_img.name

            try:
                workflow_kwargs: Dict[str, Any] = {
                    "workspace_name": self._workspace,
                    "workflow_id": self._workflow_id,
                    "images": {self._image_input_name: tmp_img_path},
                    "use_cache": self._use_cache,
                }
                if classes_list:
                    workflow_kwargs["parameters"] = {"classes": classes_list}

                raw_result = client.run_workflow(**workflow_kwargs)
            finally:
                if os.path.exists(tmp_img_path):
                    try:
                        os.remove(tmp_img_path)
                    except OSError:
                        pass

        except ImportError:
            logger.info("inference-sdk not available; using direct HTTP REST invocation")
            raw_result = self._call_workflow_http(image_bytes, classes_list)
        except Exception as sdk_err:
            err_msg = str(sdk_err)
            logger.warning("inference-sdk run_workflow call failed: %s; trying direct HTTP", err_msg)
            # Re-raise authentication or not-found errors immediately without retrying
            if "401" in err_msg or "Unauthorized" in err_msg:
                raise RoboflowError(f"Roboflow API authentication failed (401): {err_msg}")
            if "404" in err_msg or "not found" in err_msg.lower():
                raise RoboflowError(f"Roboflow workflow not found (404): {err_msg}")
            # Try single direct HTTP attempt
            raw_result = self._call_workflow_http(image_bytes, classes_list)

        if raw_result is None:
            raise RoboflowError("Roboflow workflow returned an empty response.")

        return self._parse_workflow_output(raw_result, image_width, image_height)

    def _call_workflow_http(
        self,
        image_bytes: bytes,
        classes_list: Optional[List[str]] = None,
    ) -> Any:
        """
        Direct single-request HTTP call to serverless workflow endpoint with no retries.
        """
        import httpx

        # Standard Roboflow workflow URL pattern:
        url = f"{self._api_url}/{self._workspace}/workflows/{self._workflow_id}"
        image_b64 = base64.b64encode(image_bytes).decode("utf-8")

        inputs_payload: Dict[str, Any] = {
            self._image_input_name: {
                "type": "base64",
                "value": image_b64,
            }
        }
        if classes_list:
            inputs_payload["classes"] = classes_list

        payload = {
            "api_key": self._api_key,
            "inputs": inputs_payload,
            "use_cache": self._use_cache,
        }

        headers = {
            "Content-Type": "application/json",
            "Authorization": f"Bearer {self._api_key}",
        }

        try:
            with httpx.Client(timeout=self._timeout) as client:
                response = client.post(url, json=payload, headers=headers)

            if response.status_code == 401:
                raise RoboflowError("Roboflow API authentication failed (401). Verify ROBOFLOW_API_KEY.")
            if response.status_code == 404:
                # Try legacy URL pattern as fallback: /infer/workflows/{workspace}/{workflow_id}
                legacy_url = f"{self._api_url}/infer/workflows/{self._workspace}/{self._workflow_id}"
                with httpx.Client(timeout=self._timeout) as fallback_client:
                    fb_resp = fallback_client.post(legacy_url, json=payload, headers=headers)
                if fb_resp.status_code == 200:
                    return fb_resp.json()
                raise RoboflowError(
                    f"Roboflow workflow '{self._workspace}/{self._workflow_id}' not found (404). "
                    f"Response: {response.text[:300]}"
                )
            if response.status_code == 429:
                raise RoboflowError("Roboflow API rate limit exceeded (429).")
            if response.status_code >= 400:
                raise RoboflowError(
                    f"Roboflow workflow HTTP {response.status_code}: {response.text[:500]}"
                )

            return response.json()

        except httpx.TimeoutException:
            raise RoboflowError(f"Roboflow workflow request timed out after {self._timeout}s")
        except httpx.RequestError as exc:
            raise RoboflowError(f"Failed to connect to Roboflow workflow API: {exc}")

    def _run_direct_model_inference(
        self,
        image_bytes: bytes,
        image_width: int,
        image_height: int,
    ) -> Tuple[List[DetectedDamage], List[DetectedComponent], float, Dict[str, Any]]:
        """Legacy direct object detection endpoint: https://detect.roboflow.com/{model_id}"""
        import httpx

        url = f"{self._api_url}/{self._model_id}"
        params = {
            "api_key": self._api_key,
            "confidence": str(self._confidence_threshold),
        }
        image_b64 = base64.b64encode(image_bytes).decode("utf-8")

        with httpx.Client(timeout=self._timeout) as client:
            response = client.post(
                url,
                params=params,
                content=image_b64,
                headers={"Content-Type": "application/x-www-form-urlencoded"},
            )

        if response.status_code != 200:
            raise RoboflowError(f"Roboflow model returned HTTP {response.status_code}: {response.text[:300]}")

        data = response.json()
        damages, components, top_conf, meta = self._parse_workflow_output(
            data, image_width, image_height
        )
        return damages, components, top_conf, meta

    def _parse_workflow_output(
        self,
        raw_result: Any,
        image_width: int,
        image_height: int,
    ) -> Tuple[List[DetectedDamage], List[DetectedComponent], float, Dict[str, Any]]:
        """
        Extract all valid predictions returned by the workflow, including:
        Bonnet-Damage, Doorouter-Damage, Fender-Damage, Front-Bumper-Damage,
        Front-Windscreen-Damage, and any other damage classes.
        """
        predictions, visualization_ref = self._extract_predictions_and_visualizations(raw_result)
        logger.info("Extracted %d predictions from workflow result", len(predictions))

        img_area = float(image_width * image_height)
        detected_damages: List[DetectedDamage] = []
        all_components: List[DetectedComponent] = []
        top_confidence: float = 0.0

        for pred in predictions:
            raw_class = str(pred.get("class", pred.get("label", pred.get("name", "damage")))).strip()
            confidence = float(pred.get("confidence", pred.get("score", 0.0)))

            if confidence < self._confidence_threshold:
                continue

            # Extract bounding box honestly (supports center format, corner format, polygon points)
            box, area_ratio, is_polygon = self._extract_bounding_box(
                pred, image_width, image_height, img_area
            )

            # Accept whatever the workflow detects!
            canonical_cat = _format_class_name(raw_class)
            description = _generate_description(canonical_cat, has_polygon=is_polygon)

            if confidence > top_confidence:
                top_confidence = confidence

            damage = DetectedDamage(
                category=canonical_cat,
                confidence=round(confidence, 4),
                box=box,
                area_ratio=round(area_ratio, 4),
                description=description,
            )
            detected_damages.append(damage)

            # Component representation for Spring Boot backward compatibility
            all_components.append(
                DetectedComponent(
                    component=canonical_cat,
                    confidence=round(confidence, 4),
                    description=description,
                )
            )

        metadata: Dict[str, Any] = {
            "workflow_id": self._workflow_id,
            "workspace": self._workspace,
            "damage_count": len(detected_damages),
            "top_confidence": round(top_confidence, 4),
            "annotated_image_available": bool(visualization_ref),
        }
        if visualization_ref:
            # Store visualization reference (URL or summary string, avoid heavy data)
            metadata["visualization_reference"] = visualization_ref

        logger.info(
            "Workflow parsed successfully: %d damage region(s) accepted (top conf: %.2f)",
            len(detected_damages), top_confidence
        )

        return detected_damages, all_components, round(top_confidence, 4), metadata

    def _extract_predictions_and_visualizations(
        self, result: Any
    ) -> Tuple[List[Dict[str, Any]], Optional[str]]:
        """
        Recursively traverses workflow result objects and extracts prediction items
        and any visualization references.
        """
        predictions: List[Dict[str, Any]] = []
        visualization_ref: Optional[str] = None

        if isinstance(result, list):
            for item in result:
                preds, vis = self._extract_predictions_and_visualizations(item)
                predictions.extend(preds)
                if vis and not visualization_ref:
                    visualization_ref = vis
            return predictions, visualization_ref

        if not isinstance(result, dict):
            return [], None

        # Check for annotated/visualization image output blocks
        for key, val in result.items():
            if isinstance(val, dict):
                if val.get("type") == "url" and "value" in val:
                    visualization_ref = val["value"]
                elif val.get("type") == "base64":
                    visualization_ref = "base64_visual_render_available"
            elif isinstance(val, str) and (val.startswith("http://") or val.startswith("https://")):
                if "image" in key.lower() or "visual" in key.lower() or "annotat" in key.lower():
                    visualization_ref = val

        # Check 'outputs' array
        if "outputs" in result and isinstance(result["outputs"], list):
            for output in result["outputs"]:
                preds, vis = self._extract_predictions_and_visualizations(output)
                predictions.extend(preds)
                if vis and not visualization_ref:
                    visualization_ref = vis
            return predictions, visualization_ref

        # Check direct 'predictions' key
        if "predictions" in result:
            preds = result["predictions"]
            if isinstance(preds, list):
                return preds, visualization_ref
            elif isinstance(preds, dict):
                return self._extract_predictions_and_visualizations(preds)

        # Iterate over output blocks
        for key, value in result.items():
            if isinstance(value, dict) and "predictions" in value:
                preds = value["predictions"]
                if isinstance(preds, list):
                    predictions.extend(preds)
            elif isinstance(value, list) and all(
                isinstance(x, dict) and ("class" in x or "confidence" in x or "points" in x)
                for x in value
            ):
                predictions.extend(value)

        return predictions, visualization_ref

    def _extract_bounding_box(
        self,
        pred: Dict[str, Any],
        image_width: int,
        image_height: int,
        img_area: float,
    ) -> Tuple[BoundingBox, float, bool]:
        """
        Extracts bounding box coordinates honestly from predictions:
1. Center format (x, y, width, height)
2. Corner format (xmin, ymin, xmax, ymax)
3. Segmentation polygon points ([{"x": ..., "y": ...}])
        """
        # Center format
        if "x" in pred and "y" in pred and "width" in pred and "height" in pred:
            cx = float(pred["x"])
            cy = float(pred["y"])
            bw = float(pred["width"])
            bh = float(pred["height"])
            xmin = max(0.0, cx - bw / 2)
            ymin = max(0.0, cy - bh / 2)
            xmax = min(float(image_width), cx + bw / 2)
            ymax = min(float(image_height), cy + bh / 2)
            box_area = max(0.0, (xmax - xmin) * (ymax - ymin))
            area_ratio = min(1.0, box_area / img_area) if img_area > 0 else 0.0
            return (
                BoundingBox(xmin=round(xmin, 2), ymin=round(ymin, 2), xmax=round(xmax, 2), ymax=round(ymax, 2)),
                area_ratio,
                False,
            )

        # Corner format
        if "xmin" in pred and "ymin" in pred and "xmax" in pred and "ymax" in pred:
            xmin = max(0.0, float(pred["xmin"]))
            ymin = max(0.0, float(pred["ymin"]))
            xmax = min(float(image_width), float(pred["xmax"]))
            ymax = min(float(image_height), float(pred["ymax"]))
            box_area = max(0.0, (xmax - xmin) * (ymax - ymin))
            area_ratio = min(1.0, box_area / img_area) if img_area > 0 else 0.0
            return (
                BoundingBox(xmin=round(xmin, 2), ymin=round(ymin, 2), xmax=round(xmax, 2), ymax=round(ymax, 2)),
                area_ratio,
                False,
            )

        # Segmentation polygon points
        if "points" in pred and isinstance(pred["points"], list) and len(pred["points"]) > 0:
            xs = [float(p.get("x", 0)) for p in pred["points"] if "x" in p]
            ys = [float(p.get("y", 0)) for p in pred["points"] if "y" in p]
            if xs and ys:
                xmin = max(0.0, min(xs))
                ymin = max(0.0, min(ys))
                xmax = min(float(image_width), max(xs))
                ymax = min(float(image_height), max(ys))
                box_area = max(0.0, (xmax - xmin) * (ymax - ymin))
                area_ratio = min(1.0, box_area / img_area) if img_area > 0 else 0.0
                return (
                    BoundingBox(xmin=round(xmin, 2), ymin=round(ymin, 2), xmax=round(xmax, 2), ymax=round(ymax, 2)),
                    area_ratio,
                    True,  # Derived from polygon
                )

        # Fallback to full image bounds
        return (
            BoundingBox(xmin=0.0, ymin=0.0, xmax=float(image_width), ymax=float(image_height)),
            0.0,
            False,
        )


class RoboflowError(Exception):
    """Raised when the Roboflow API or Workflow execution fails."""
    pass