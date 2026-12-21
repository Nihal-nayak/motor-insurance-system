"""
PyTorch Model Loading and Inference Lifecycle Manager.

Manages the singleton Faster R-CNN model instance used by the FastAPI service.
Supports:
1. Safe loading of trained CarDD Faster R-CNN weights (.pth).
2. Explicit, honest reporting of MODEL_NOT_CONFIGURED when weights are missing.
3. Batched or single-image inference producing bounding boxes and confidence scores.
"""

import logging
import os
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

from PIL import Image

from app.config import settings
from app.dataset.cardd_dataset import CARDD_CATEGORIES, CARDD_CATEGORY_DESCRIPTIONS
from app.schemas.assessment import BoundingBox, DetectedDamage

logger = logging.getLogger(__name__)


class VehicleDamageDetectionModel:
    """
    Wrapper around the Faster R-CNN PyTorch model for vehicle damage detection.
    """

    def __init__(self):
        self._model = None
        self._device = None
        self._is_loaded: bool = False
        self._metadata: Dict[str, Any] = {}

    @property
    def is_loaded(self) -> bool:
        """Whether a trained model is loaded and ready for inference."""
        return self._is_loaded

    @property
    def device_name(self) -> str:
        """Human-readable name of the compute device (e.g. cuda / cpu)."""
        if self._device is not None:
            return str(self._device)
        return "uninitialized"

    def load(self) -> bool:
        """
        Attempt to load the Faster R-CNN model weights from the configured path.

        Returns:
            True if weights were loaded successfully, False otherwise.
        """
        model_path = settings.model_path

        if not model_path or not model_path.strip():
            logger.warning(
                "MODEL_PATH is empty or not configured. "
                "AI service will start in MODEL_NOT_CONFIGURED mode."
            )
            self._is_loaded = False
            return False

        if not os.path.isfile(model_path):
            logger.warning(
                "Model checkpoint file not found at: %s. "
                "AI service will report MODEL_NOT_CONFIGURED until weights are trained and installed. "
                "See ai-service/README.md for dataset setup and training commands.",
                model_path,
            )
            self._is_loaded = False
            return False

        try:
            import torch
            from app.models.faster_rcnn import get_device, load_model_from_checkpoint

            self._device = get_device(settings.device)
            self._model, self._metadata = load_model_from_checkpoint(
                checkpoint_path=model_path,
                device=self._device,
            )
            self._is_loaded = True
            logger.info(
                "Successfully loaded Faster R-CNN model from '%s' on device '%s'",
                model_path,
                self._device,
            )
            return True

        except Exception as error:
            logger.error("Failed to load model checkpoint: %s", error, exc_info=True)
            self._is_loaded = False
            return False

    def predict(
        self,
        image: Image.Image,
        confidence_threshold: Optional[float] = None,
    ) -> Tuple[List[DetectedDamage], float]:
        """
        Run Faster R-CNN inference on a PIL Image.

        Args:
            image: PIL RGB Image.
            confidence_threshold: Minimum confidence score to keep a detection (defaults to settings).

        Returns:
            Tuple of (list_of_detected_damages, top_confidence).
        """
        if not self._is_loaded or self._model is None:
            raise RuntimeError(
                "Cannot perform inference: No trained model checkpoint is loaded."
            )

        import torch
        from torchvision.transforms import functional as F

        thresh = (
            confidence_threshold
            if confidence_threshold is not None
            else settings.confidence_threshold
        )

        img_w, img_h = image.size
        img_area = float(img_w * img_h)

        # Convert to tensor [3, H, W] in [0, 1]
        img_tensor = F.to_tensor(image).to(self._device)

        self._model.eval()
        with torch.no_grad():
            predictions = self._model([img_tensor])

        if not predictions:
            return [], 0.0

        pred = predictions[0]
        boxes = pred.get("boxes", torch.empty((0, 4))).cpu().numpy()
        labels = pred.get("labels", torch.empty((0,), dtype=torch.int64)).cpu().numpy()
        scores = pred.get("scores", torch.empty((0, 4))).cpu().numpy()

        detected_damages: List[DetectedDamage] = []
        top_confidence: float = 0.0

        for box, label_idx, score in zip(boxes, labels, scores):
            conf = float(score)
            if conf < thresh:
                continue

            # Class index 0 is __background__, 1..6 are CarDD categories
            cat_name = CARDD_CATEGORIES.get(int(label_idx), "unknown_damage")
            description = CARDD_CATEGORY_DESCRIPTIONS.get(
                cat_name, f"Detected {cat_name} on vehicle exterior"
            )

            x1, y1, x2, y2 = [float(coord) for coord in box]
            # Clip coordinates to image boundary
            x1 = max(0.0, min(float(img_w), x1))
            y1 = max(0.0, min(float(img_h), y1))
            x2 = max(0.0, min(float(img_w), x2))
            y2 = max(0.0, min(float(img_h), y2))

            box_area = max(0.0, (x2 - x1) * (y2 - y1))
            area_ratio = min(1.0, box_area / img_area) if img_area > 0 else 0.0

            if conf > top_confidence:
                top_confidence = conf

            detected_damages.append(
                DetectedDamage(
                    category=cat_name,
                    confidence=round(conf, 4),
                    box=BoundingBox(
                        xmin=round(x1, 2),
                        ymin=round(y1, 2),
                        xmax=round(x2, 2),
                        ymax=round(y2, 2),
                    ),
                    area_ratio=round(area_ratio, 4),
                    description=description,
                )
            )

        logger.info(
            "Inference completed: %d damages detected above threshold %.2f",
            len(detected_damages),
            thresh,
        )

        return detected_damages, round(top_confidence, 4)


# Shared singleton instance
damage_model = VehicleDamageDetectionModel()
