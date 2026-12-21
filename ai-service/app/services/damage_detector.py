"""
Main Vehicle Damage Detection and Assessment Orchestrator.

Coordinates:
1. Image validation and quality diagnostics.
2. Faster R-CNN local inference OR Roboflow external inference.
3. Provisional severity estimation heuristics.
4. Response synthesis matching Spring Boot backend specifications.

Provider selection:
- If a locally-trained Faster R-CNN checkpoint is loaded, local inference is used.
- Otherwise, if Roboflow credentials are configured, external cloud inference is used.
- If neither is available, MODEL_NOT_CONFIGURED is returned honestly.
"""

import logging
from typing import List, Optional, Tuple

from app.config import settings
from app.models.model_loader import damage_model
from app.schemas.assessment import (
    AssessmentResponse,
    AssessmentStatus,
    DetectedComponent,
    DetectedDamage,
    Severity,
)
from app.services.image_processor import (
    decode_image_to_pil,
    get_image_quality_warnings,
    validate_image,
)
from app.services.severity_estimator import ProvisionalSeverityEstimator

logger = logging.getLogger(__name__)

# Lazy-initialized Roboflow provider singleton
_roboflow_provider = None


def _get_roboflow_provider():
    """Get or create the Roboflow provider singleton (lazy init)."""
    global _roboflow_provider
    if _roboflow_provider is None:
        from app.services.roboflow_provider import RoboflowProvider
        _roboflow_provider = RoboflowProvider()
    return _roboflow_provider


def assess_damage(image_bytes: bytes) -> AssessmentResponse:
    """
    Run the complete vehicle damage assessment pipeline on an uploaded image.

    Pipeline steps:
    1. Validate image format, integrity, and minimum size.
    2. Analyze image photographic quality (blur, lighting, resolution).
    3. Verify whether the trained Faster R-CNN model checkpoint is available.
    4. Run object detection inference to localize damage bounding boxes.
    5. Apply provisional heuristic severity estimation.
    6. Construct structured JSON response for Spring Boot integration.

    Args:
        image_bytes: Raw bytes of the uploaded photo.

    Returns:
        AssessmentResponse with detections, severity, findings, and warnings.
    """
    # Step 1: Image validation
    is_valid, validation_error = validate_image(image_bytes)
    if not is_valid:
        logger.warning("Uploaded image failed validation: %s", validation_error)
        return AssessmentResponse(
            provider=settings.model_provider,
            modelName=settings.model_name,
            modelVersion=settings.model_version,
            severity=Severity.UNKNOWN,
            confidence=0.0,
            findings=f"Image validation failed: {validation_error}",
            detectedDamages=[],
            detectedComponents=[],
            assessmentStatus=AssessmentStatus.IMAGE_INVALID,
            warnings=[validation_error],
        )

    # Step 2: Quality diagnostics
    warnings: List[str] = get_image_quality_warnings(image_bytes)

    # Step 3: Determine inference provider
    # Priority: 1) Local Faster R-CNN model, 2) Roboflow Hosted Workflow
    extra_components: List[DetectedComponent] = []

    if damage_model.is_loaded:
        # Local model inference
        detected_damages, top_confidence, provider_name, model_name = (
            _run_local_inference(image_bytes, warnings)
        )
        if detected_damages is None:
            # Local inference failed, return error response
            return _build_error_response(top_confidence, warnings)
    else:
        # Try Roboflow external provider
        roboflow = _get_roboflow_provider()
        if roboflow.is_configured:
            (
                detected_damages,
                extra_components,
                top_confidence,
                provider_name,
                model_name,
            ) = _run_roboflow_inference(image_bytes, warnings)
            if detected_damages is None:
                # Roboflow failed, return error response
                return _build_error_response(top_confidence, warnings)
        else:
            # No inference provider available
            logger.info(
                "No inference provider available — "
                "returning honest MODEL_NOT_CONFIGURED status"
            )
            return AssessmentResponse(
                provider=settings.model_provider,
                modelName=settings.model_name,
                modelVersion=settings.model_version,
                severity=Severity.UNKNOWN,
                confidence=0.0,
                findings=(
                    "[MODEL_NOT_CONFIGURED] Vehicle damage detection model is not yet configured. "
                    "The image passed validation, but inference was not executed because "
                    "no local trained checkpoint (.pth) is loaded and no external AI provider "
                    "(Roboflow) is configured. "
                    "Set ROBOFLOW_API_KEY and ROBOFLOW_WORKFLOW_ID in .env for cloud inference, "
                    "or train a local model per ai-service/README.md."
                ),
                detectedDamages=[],
                detectedComponents=[],
                assessmentStatus=AssessmentStatus.MODEL_NOT_CONFIGURED,
                warnings=warnings + [
                    "MODEL_NOT_CONFIGURED: No local checkpoint and no external AI provider configured."
                ],
            )

    # Step 4: Heuristic severity estimation
    estimated_severity, rationale, sev_confidence = (
        ProvisionalSeverityEstimator.estimate_severity(detected_damages)
    )

    # Step 5: Map to backward-compatible DetectedComponent list for Spring Boot
    detected_components: List[DetectedComponent] = [
        DetectedComponent(
            component=damage.category,
            confidence=damage.confidence,
            description=damage.description,
        )
        for damage in detected_damages
    ]
    # Add any extra components from the provider (e.g. segmentation parts)
    for ec in extra_components:
        if not any(dc.component == ec.component for dc in detected_components):
            detected_components.append(ec)

    # Overall confidence is the max of top detection confidence and severity confidence
    overall_confidence = (
        round(max(top_confidence, sev_confidence), 4)
        if detected_damages
        else 0.0
    )

    # Format findings text
    if detected_damages:
        categories_summary = ", ".join(
            f"{d.category} ({d.confidence * 100:.1f}%)"
            for d in detected_damages[:6]
        )
        findings_text = (
            f"Detected {len(detected_damages)} damage region(s): {categories_summary}. "
            f"{rationale} "
            f"[Provider: {provider_name}, Model/Workflow: {model_name}]"
        )
    else:
        findings_text = (
            "No vehicle damage detected above the confidence threshold "
            f"({settings.confidence_threshold:.2f}). Vehicle exterior appears intact or damage is below threshold. "
            "[Advisory notice: Minor hairline scratches or undercarriage issues require visual inspection]. "
            f"[Provider: {provider_name}]"
        )

    # Mandatory advisory warning appended to every response
    warnings.append(
        "Advisory Notice: AI damage assessment is intended for triage decision support only. "
        "It does not automatically authorize, settle, or decline insurance claims."
    )

    return AssessmentResponse(
        provider=provider_name,
        modelName=model_name,
        modelVersion=settings.model_version,
        severity=estimated_severity,
        confidence=overall_confidence,
        findings=findings_text,
        detectedDamages=detected_damages,
        detectedComponents=detected_components,
        assessmentStatus=AssessmentStatus.COMPLETED,
        warnings=warnings,
    )


def _run_local_inference(
    image_bytes: bytes,
    warnings: List[str],
) -> Tuple[Optional[List[DetectedDamage]], float, str, str]:
    """
    Run inference using the locally-loaded Faster R-CNN model.

    Returns:
        (detected_damages, top_confidence, provider_name, model_name)
        detected_damages is None if inference failed.
    """
    try:
        pil_image = decode_image_to_pil(image_bytes)
        detected_damages, top_confidence = damage_model.predict(pil_image)
        return detected_damages, top_confidence, settings.model_provider, settings.model_name

    except Exception as error:
        logger.error("Local inference execution failed: %s", error, exc_info=True)
        warnings.append(f"Local inference error: {str(error)}")
        return None, 0.0, settings.model_provider, settings.model_name


def _run_roboflow_inference(
    image_bytes: bytes,
    warnings: List[str],
) -> Tuple[
    Optional[List[DetectedDamage]],
    List[DetectedComponent],
    float,
    str,
    str,
]:
    """
    Run inference using the Roboflow external API / Hosted Workflow.

    Returns:
        (detected_damages, all_components, top_confidence, provider_name, model_name)
        detected_damages is None if inference failed.
    """
    from app.services.roboflow_provider import RoboflowError

    roboflow = _get_roboflow_provider()
    try:
        pil_image = decode_image_to_pil(image_bytes)
        img_w, img_h = pil_image.size

        (
            detected_damages,
            all_components,
            top_confidence,
            metadata,
        ) = roboflow.detect_damage(
            image_bytes=image_bytes,
            image_width=img_w,
            image_height=img_h,
        )

        if metadata.get("visualization_reference"):
            warnings.append(
                f"Annotated visualization available from workflow: {metadata['visualization_reference']}"
            )

        warnings.append(
            f"Inference performed by external Roboflow provider ({roboflow.model_name}). "
            "Results are advisory and subject to external model accuracy."
        )
        return (
            detected_damages,
            all_components,
            top_confidence,
            roboflow.provider_name,
            roboflow.model_name,
        )

    except RoboflowError as error:
        logger.error("Roboflow inference failed: %s", error)
        warnings.append(f"Roboflow inference error: {str(error)}")
        return None, [], 0.0, roboflow.provider_name, roboflow.model_name

    except Exception as error:
        logger.error("Unexpected error during Roboflow inference: %s", error, exc_info=True)
        warnings.append(f"External inference error: {str(error)}")
        return None, [], 0.0, roboflow.provider_name, roboflow.model_name


def _build_error_response(
    top_confidence: float,
    warnings: List[str],
) -> AssessmentResponse:
    """Build a PROCESSING_FAILED response when inference fails."""
    return AssessmentResponse(
        provider=settings.model_provider,
        modelName=settings.model_name,
        modelVersion=settings.model_version,
        severity=Severity.UNKNOWN,
        confidence=0.0,
        findings="AI model inference encountered an error. See warnings for details.",
        detectedDamages=[],
        detectedComponents=[],
        assessmentStatus=AssessmentStatus.PROCESSING_FAILED,
        warnings=warnings,
    )
