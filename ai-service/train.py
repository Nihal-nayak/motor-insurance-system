"""
CLI Entry Point for Training the CarDD Faster R-CNN Vehicle Damage Detector.

Usage:
    # Train using CPU or auto-detected GPU
    python train.py --data-dir path/to/cardd_dataset --epochs 15 --batch-size 2

    # Generate a mini sample dataset and run a 1-epoch dry-run test
    python train.py --sample-run

Official CarDD dataset:
    https://cardd-ustc.github.io/
"""

import argparse
import logging
import sys
import tempfile
from pathlib import Path

# Add project root to sys.path
sys.path.insert(0, str(Path(__file__).resolve().parent))

from app.dataset.cardd_dataset import create_sample_cardd_dataset, validate_cardd_directory
from training.trainer import CarDDTrainer

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger("train")


def main():
    parser = argparse.ArgumentParser(
        description="Train Faster R-CNN ResNet-50-FPN on CarDD vehicle damage dataset."
    )
    parser.add_argument(
        "--data-dir",
        type=str,
        default="data/cardd",
        help="Path to the CarDD dataset root directory.",
    )
    parser.add_argument(
        "--output-dir",
        type=str,
        default="models",
        help="Directory to save trained model checkpoints (.pth).",
    )
    parser.add_argument(
        "--epochs",
        type=int,
        default=15,
        help="Number of training epochs (default: 15).",
    )
    parser.add_argument(
        "--batch-size",
        type=int,
        default=2,
        help="Batch size per training step (default: 2, recommended for 4GB VRAM).",
    )
    parser.add_argument(
        "--lr",
        type=float,
        default=0.005,
        help="Initial learning rate for SGD optimizer (default: 0.005).",
    )
    parser.add_argument(
        "--weight-decay",
        type=float,
        default=0.0005,
        help="Weight decay for regularization (default: 0.0005).",
    )
    parser.add_argument(
        "--device",
        type=str,
        default="auto",
        choices=["auto", "cuda", "cpu"],
        help="Compute device (auto, cuda, cpu).",
    )
    parser.add_argument(
        "--no-pretrained",
        action="store_true",
        help="Train from scratch without COCO pretrained backbone weights.",
    )
    parser.add_argument(
        "--sample-run",
        action="store_true",
        help="Generate a temporary synthetic sample dataset and run 1 epoch for verification.",
    )

    args = parser.parse_args()

    if args.sample_run:
        logger.info("Initializing synthetic sample CarDD dataset for dry-run verification...")
        tmp_dir = tempfile.mkdtemp(prefix="cardd_sample_")
        create_sample_cardd_dataset(tmp_dir, num_samples=6)
        data_dir = tmp_dir
        epochs = 1
        logger.info("Sample dataset generated at: %s", data_dir)
    else:
        data_dir = args.data_dir
        epochs = args.epochs

        is_valid, msg, _ = validate_cardd_directory(data_dir)
        if not is_valid:
            logger.error("Dataset validation failed: %s", msg)
            logger.error(
                "Please download the official CarDD dataset from https://cardd-ustc.github.io/\n"
                "Or run with '--sample-run' to test the pipeline with synthetic sample data."
            )
            sys.exit(1)

    trainer = CarDDTrainer(
        data_dir=data_dir,
        output_dir=args.output_dir,
        num_epochs=epochs,
        batch_size=args.batch_size,
        learning_rate=args.lr,
        weight_decay=args.weight_decay,
        device=args.device,
        pretrained=not args.no_pretrained,
    )

    best_checkpoint = trainer.train()
    logger.info("Training finished successfully. Checkpoint saved: %s", best_checkpoint)


if __name__ == "__main__":
    main()
