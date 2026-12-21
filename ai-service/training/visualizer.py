"""
Vehicle Damage Prediction Visualizer.

Renders detected damage bounding boxes, category tags, confidence scores,
and provisional severity summaries onto vehicle photographs.
"""

import logging
from pathlib import Path
from typing import Dict, List, Optional, Tuple

try:
    import cv2
except ImportError:
    cv2 = None

import numpy as np
from PIL import Image, ImageDraw, ImageFont

from app.schemas.assessment import DetectedDamage, Severity
from app.services.severity_estimator import ProvisionalSeverityEstimator

logger = logging.getLogger(__name__)

# BGR color mapping for each CarDD damage category
CATEGORY_COLORS: Dict[str, Tuple[int, int, int]] = {
    "dent": (0, 165, 255),           # Orange
    "scratch": (255, 200, 0),        # Cyan / Blue
    "crack": (200, 0, 200),          # Purple / Magenta
    "glass shatter": (0, 0, 255),    # Red
    "lamp broken": (0, 215, 255),    # Gold / Amber
    "tire flat": (0, 200, 0),        # Green
    "default": (180, 180, 180),      # Gray
}


class DamageVisualizer:
    """
    Renders vehicle damage detections on images.
    """

    @classmethod
    def draw_detections(
        cls,
        image: Image.Image,
        detections: List[DetectedDamage],
        severity: Optional[Severity] = None,
        confidence: Optional[float] = None,
    ) -> Image.Image:
        """
        Draw bounding boxes, labels, and an advisory severity banner on a PIL Image.

        Args:
            image: Original PIL RGB Image.
            detections: List of DetectedDamage instances.
            severity: Optional overall Severity enum.
            confidence: Optional overall confidence score.

        Returns:
            Annotated PIL RGB Image.
        """
        annotated = image.copy().convert("RGB")
        draw = ImageDraw.Draw(annotated)
        width, height = annotated.size

        # Default severity if not provided
        if severity is None and detections:
            severity, _, sev_conf = ProvisionalSeverityEstimator.estimate_severity(detections)
            confidence = confidence or sev_conf

        # Draw each detected damage bounding box
        for damage in detections:
            box = damage.box
            cat = damage.category.lower().strip()
            # RGB color
            bgr = CATEGORY_COLORS.get(cat, CATEGORY_COLORS["default"])
            rgb = (bgr[2], bgr[1], bgr[0])

            # Draw rectangle border
            for offset in range(3):
                draw.rectangle(
                    [
                        box.xmin - offset,
                        box.ymin - offset,
                        box.xmax + offset,
                        box.ymax + offset,
                    ],
                    outline=rgb,
                )

            # Label text
            label_text = f"{damage.category.upper()} {damage.confidence * 100:.0f}%"

            # Draw background tag for text
            text_x = max(0.0, box.xmin)
            text_y = max(0.0, box.ymin - 16.0)
            tag_w = len(label_text) * 7.5 + 8
            tag_h = 16

            draw.rectangle(
                [text_x, text_y, text_x + tag_w, text_y + tag_h],
                fill=rgb,
            )
            draw.text((text_x + 4, text_y + 1), label_text, fill=(255, 255, 255))

        # Draw top banner if severity is provided
        if severity:
            banner_h = 32
            sev_color = (
                (220, 50, 50)
                if severity in (Severity.SEVERE, Severity.CRITICAL)
                else (240, 150, 20)
                if severity == Severity.MODERATE
                else (50, 180, 50)
                if severity == Severity.MINOR
                else (100, 100, 100)
            )

            draw.rectangle([0, 0, width, banner_h], fill=(30, 30, 35))
            draw.rectangle([0, banner_h - 3, width, banner_h], fill=sev_color)

            summary_text = (
                f"SEVERITY: {severity.value} | "
                f"CONFIDENCE: {(confidence or 0.0) * 100:.1f}% | "
                f"DAMAGES: {len(detections)} REGION(S) [ADVISORY ONLY]"
            )
            draw.text((12, 8), summary_text, fill=(255, 255, 255))

        return annotated

    @classmethod
    def visualize_file(
        cls,
        image_path: str,
        output_path: str,
        checkpoint_path: Optional[str] = None,
        confidence_threshold: float = 0.50,
    ) -> str:
        """
        Run inference on an image file and save the annotated visualization.

        Args:
            image_path: Source vehicle photo path.
            output_path: Destination path for annotated photo.
            checkpoint_path: Path to Faster R-CNN .pth checkpoint.
            confidence_threshold: Minimum detection confidence.

        Returns:
            Absolute path to annotated output file.
        """
        src = Path(image_path)
        dest = Path(output_path)
        dest.parent.mkdir(parents=True, exist_ok=True)

        if not src.is_file():
            raise FileNotFoundError(f"Source image not found: {image_path}")

        image = Image.open(src).convert("RGB")

        detections: List[DetectedDamage] = []
        overall_conf = 0.0
        severity = Severity.UNKNOWN

        if checkpoint_path and Path(checkpoint_path).is_file():
            from app.models.model_loader import VehicleDamageDetectionModel

            model_wrapper = VehicleDamageDetectionModel()
            # Temporarily set model path
            from app.config import settings
            orig_path = settings.model_path
            settings.model_path = checkpoint_path
            try:
                if model_wrapper.load():
                    detections, overall_conf = model_wrapper.predict(
                        image,
                        confidence_threshold=confidence_threshold,
                    )
                    severity, _, _ = ProvisionalSeverityEstimator.estimate_severity(detections)
            finally:
                settings.model_path = orig_path

        annotated_img = cls.draw_detections(
            image=image,
            detections=detections,
            severity=severity,
            confidence=overall_conf,
        )

        annotated_img.save(dest, format="JPEG", quality=92)
        logger.info("Saved damage visualization to: %s", dest.resolve())
        return str(dest.resolve())
