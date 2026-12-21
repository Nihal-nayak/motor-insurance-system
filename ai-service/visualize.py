"""
CLI Entry Point for Visualizing Vehicle Damage Detections.

Usage:
    # Run model inference and draw detected damage boxes
    python visualize.py --image path/to/car.jpg --checkpoint models/cardd_faster_rcnn_best.pth --output annotated.jpg

    # Generate a demo visualization to verify drawing components
    python visualize.py --demo
"""

import argparse
import logging
import sys
from pathlib import Path

# Add project root to sys.path
sys.path.insert(0, str(Path(__file__).resolve().parent))

from PIL import Image, ImageDraw

from app.schemas.assessment import BoundingBox, DetectedDamage, Severity
from training.visualizer import DamageVisualizer

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger("visualize")


def run_demo(output_path: str):
    """Generate a sample car surface image with sample detections to demonstrate visualizer."""
    width, height = 800, 600
    img = Image.new("RGB", (width, height), color=(130, 135, 140))
    draw = ImageDraw.Draw(img)

    # Draw mock vehicle body lines
    draw.rectangle([50, 200, 750, 520], fill=(90, 95, 100), outline=(50, 50, 50), width=4)
    draw.polygon([(180, 200), (300, 100), (600, 100), (680, 200)], fill=(70, 75, 80))
    draw.ellipse([140, 460, 260, 580], fill=(20, 20, 20))  # Wheel
    draw.ellipse([540, 460, 660, 580], fill=(20, 20, 20))  # Wheel

    # Sample damage detections
    sample_detections = [
        DetectedDamage(
            category="dent",
            confidence=0.88,
            box=BoundingBox(xmin=320.0, ymin=240.0, xmax=460.0, ymax=360.0),
            area_ratio=0.035,
            description="Visible dent on front passenger door panel",
        ),
        DetectedDamage(
            category="scratch",
            confidence=0.92,
            box=BoundingBox(xmin=220.0, ymin=380.0, xmax=520.0, ymax=410.0),
            area_ratio=0.018,
            description="Deep horizontal scratch along lower sill",
        ),
        DetectedDamage(
            category="lamp broken",
            confidence=0.79,
            box=BoundingBox(xmin=60.0, ymin=230.0, xmax=140.0, ymax=310.0),
            area_ratio=0.013,
            description="Fractured headlight casing",
        ),
    ]

    annotated = DamageVisualizer.draw_detections(
        image=img,
        detections=sample_detections,
        severity=Severity.MODERATE,
        confidence=0.86,
    )
    annotated.save(output_path, format="JPEG", quality=92)
    logger.info("Demo damage visualization saved to: %s", Path(output_path).resolve())


def main():
    parser = argparse.ArgumentParser(
        description="Visualize Faster R-CNN vehicle damage detections on images."
    )
    parser.add_argument(
        "--image",
        type=str,
        default=None,
        help="Path to vehicle damage photograph.",
    )
    parser.add_argument(
        "--output",
        type=str,
        default="annotated_damage.jpg",
        help="Destination path for annotated image (default: annotated_damage.jpg).",
    )
    parser.add_argument(
        "--checkpoint",
        type=str,
        default="models/cardd_faster_rcnn_best.pth",
        help="Path to trained model checkpoint (.pth).",
    )
    parser.add_argument(
        "--conf-threshold",
        type=float,
        default=0.50,
        help="Minimum confidence threshold for detections (default: 0.50).",
    )
    parser.add_argument(
        "--demo",
        action="store_true",
        help="Generate a demo visualization on synthetic image to verify graphics pipeline.",
    )

    args = parser.parse_args()

    if args.demo or not args.image:
        if not args.demo and not args.image:
            logger.info("No --image specified. Running --demo mode...")
        run_demo(args.output)
        return

    dest = DamageVisualizer.visualize_file(
        image_path=args.image,
        output_path=args.output,
        checkpoint_path=args.checkpoint,
        confidence_threshold=args.conf_threshold,
    )
    logger.info("Visualization complete: %s", dest)


if __name__ == "__main__":
    main()
