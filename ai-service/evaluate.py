"""
CLI Entry Point for Evaluating the CarDD Faster R-CNN Vehicle Damage Detector.

Usage:
    # Evaluate a trained checkpoint on CarDD validation set
    python evaluate.py --checkpoint models/cardd_faster_rcnn_best.pth --data-dir path/to/cardd --split val

    # Verify evaluation pipeline with a synthetic sample split
    python evaluate.py --sample-eval

Metrics Computed:
    - Precision
    - Recall
    - mAP@50 (IoU threshold = 0.50)
    - mAP@75 (IoU threshold = 0.75)
    - mAP@50:95 (Standard COCO 10-threshold metric)
    - Per-class performance (dent, scratch, crack, glass shatter, lamp broken, tire flat)
"""

import argparse
import json
import logging
import sys
import tempfile
from pathlib import Path

# Add project root to sys.path
sys.path.insert(0, str(Path(__file__).resolve().parent))

from app.dataset.cardd_dataset import create_sample_cardd_dataset, validate_cardd_directory
from training.evaluator import CarDDEvaluator

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger("evaluate")


def main():
    parser = argparse.ArgumentParser(
        description="Evaluate trained Faster R-CNN on CarDD dataset split."
    )
    parser.add_argument(
        "--checkpoint",
        type=str,
        default="models/cardd_faster_rcnn_best.pth",
        help="Path to trained model checkpoint (.pth).",
    )
    parser.add_argument(
        "--data-dir",
        type=str,
        default="data/cardd",
        help="Path to CarDD dataset root directory.",
    )
    parser.add_argument(
        "--split",
        type=str,
        default="val",
        choices=["val", "test", "train"],
        help="Dataset split to evaluate (val, test, train).",
    )
    parser.add_argument(
        "--conf-threshold",
        type=float,
        default=0.05,
        help="Minimum confidence threshold for detections during evaluation (default: 0.05).",
    )
    parser.add_argument(
        "--device",
        type=str,
        default="auto",
        choices=["auto", "cuda", "cpu"],
        help="Compute device (auto, cuda, cpu).",
    )
    parser.add_argument(
        "--output-json",
        type=str,
        default=None,
        help="Optional path to save evaluation metrics as a JSON file.",
    )
    parser.add_argument(
        "--sample-eval",
        action="store_true",
        help="Generate a synthetic sample dataset and evaluate against initialized model for pipeline verification.",
    )

    args = parser.parse_args()

    checkpoint_path = args.checkpoint
    data_dir = args.data_dir

    if args.sample_eval:
        logger.info("Setting up synthetic sample dataset for evaluation verification...")
        tmp_dir = tempfile.mkdtemp(prefix="cardd_sample_val_")
        create_sample_cardd_dataset(tmp_dir, num_samples=6)
        data_dir = tmp_dir

        # If checkpoint does not exist, save a dummy/initialized checkpoint to test pipeline
        if not Path(checkpoint_path).is_file():
            logger.info("No checkpoint found; generating initialized checkpoint for test...")
            import torch
            from app.models.faster_rcnn import create_faster_rcnn_model, save_checkpoint
            m = create_faster_rcnn_model(pretrained_backbone=False)
            ckpt_dir = Path("models")
            ckpt_dir.mkdir(exist_ok=True)
            dummy_path = str(ckpt_dir / "temp_eval_test.pth")
            save_checkpoint(m, None, 0, {}, dummy_path)
            checkpoint_path = dummy_path

    if not Path(checkpoint_path).is_file():
        logger.error(
            "Model checkpoint file '%s' not found.\n"
            "Train a model first with: python train.py --data-dir path/to/cardd\n"
            "Or run pipeline test with: python evaluate.py --sample-eval",
            checkpoint_path,
        )
        sys.exit(1)

    is_valid, msg, _ = validate_cardd_directory(data_dir)
    if not is_valid:
        logger.error("Dataset validation failed: %s", msg)
        logger.error(
            "Acquire official CarDD data from https://cardd-ustc.github.io/\n"
            "Or run with '--sample-eval' for synthetic validation."
        )
        sys.exit(1)

    evaluator = CarDDEvaluator(
        checkpoint_path=checkpoint_path,
        data_dir=data_dir,
        split=args.split,
        device=args.device,
        confidence_threshold=args.conf_threshold,
    )

    summary = evaluator.evaluate()
    report = evaluator.format_report(summary)
    print("\n" + report + "\n")

    if args.output_json:
        out_path = Path(args.output_json)
        out_path.parent.mkdir(parents=True, exist_ok=True)
        with open(out_path, "w", encoding="utf-8") as f:
            json.dump(summary, f, indent=2)
        logger.info("Saved evaluation JSON metrics to: %s", out_path.resolve())


if __name__ == "__main__":
    main()
