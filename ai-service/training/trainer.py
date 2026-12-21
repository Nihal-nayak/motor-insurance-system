"""
CarDD Vehicle Damage Detection Model Trainer.

Handles:
1. Dataset validation and loading.
2. Faster R-CNN model creation with ResNet-50-FPN backbone and transfer learning.
3. Training loop with loss logging (classifier, box_reg, objectness, rpn_box_reg).
4. Validation loop.
5. Checkpoint saving (best and latest).
"""

import logging
import os
import time
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

try:
    import torch
    import torch.nn as nn
    from torch.utils.data import DataLoader
    TORCH_AVAILABLE = True
except ImportError:
    torch = None
    nn = None
    DataLoader = Any
    TORCH_AVAILABLE = False


def check_torch_available():
    """Raise actionable error if PyTorch is not installed."""
    if not TORCH_AVAILABLE:
        raise ImportError(
            "PyTorch and Torchvision are required for model training. "
            "Install with: pip install torch torchvision\n"
            "For CUDA support: pip install torch torchvision --index-url https://download.pytorch.org/whl/cu124"
        )

from app.dataset.cardd_dataset import (
    CARDD_CATEGORIES,
    CarDDDataset,
    collate_fn,
    validate_cardd_directory,
)
from app.models.faster_rcnn import (
    NUM_DAMAGE_CLASSES,
    create_faster_rcnn_model,
    get_device,
    save_checkpoint,
)

logger = logging.getLogger(__name__)


class CarDDTrainer:
    """
    Orchestrates the training lifecycle for Faster R-CNN vehicle damage detection.
    """

    def __init__(
        self,
        data_dir: str,
        output_dir: str = "models",
        num_epochs: int = 15,
        batch_size: int = 2,
        learning_rate: float = 0.005,
        weight_decay: float = 0.0005,
        device: str = "auto",
        pretrained: bool = True,
    ):
        """
        Initialize the trainer with hyperparameters and directory paths.

        Args:
            data_dir: Root directory of the CarDD dataset.
            output_dir: Directory where trained checkpoints (.pth) are saved.
            num_epochs: Total number of training epochs.
            batch_size: Batch size for DataLoader (default 2 to fit within 4GB VRAM).
            learning_rate: Initial learning rate for SGD optimizer.
            weight_decay: L2 regularization penalty.
            device: 'auto', 'cuda', or 'cpu'.
            pretrained: Whether to initialize backbone from COCO pretrained weights.
        """
        self.data_dir = Path(data_dir)
        self.output_dir = Path(output_dir)
        self.output_dir.mkdir(parents=True, exist_ok=True)

        self.num_epochs = num_epochs
        self.batch_size = batch_size
        self.learning_rate = learning_rate
        self.weight_decay = weight_decay
        self.pretrained = pretrained

        check_torch_available()
        self.device = get_device(device)

        # Validate dataset directory
        is_valid, msg, info = validate_cardd_directory(str(self.data_dir))
        if not is_valid:
            raise FileNotFoundError(
                f"CarDD dataset validation error: {msg}\n"
                "Please acquire the official CarDD dataset from https://cardd-ustc.github.io/"
            )
        self.dataset_info = info

    def setup_data_loaders(self) -> Tuple[DataLoader, Optional[DataLoader]]:
        """
        Initialize PyTorch DataLoaders for training and validation splits.
        """
        ann_dir = Path(self.dataset_info["annotations_dir"])
        img_dir = Path(self.dataset_info["images_dir"])

        # Locate training annotation file
        train_ann = None
        for cand in ["instances_train.json", "train.json", "train2017.json"]:
            if (ann_dir / cand).is_file():
                train_ann = ann_dir / cand
                break

        if not train_ann:
            # Fall back to first json found
            json_files = list(ann_dir.glob("*.json"))
            if json_files:
                train_ann = json_files[0]
            else:
                raise FileNotFoundError(f"No annotation JSON found in {ann_dir}")

        train_dataset = CarDDDataset(
            images_dir=str(img_dir),
            annotation_file=str(train_ann),
        )

        train_loader = DataLoader(
            train_dataset,
            batch_size=self.batch_size,
            shuffle=True,
            num_workers=0,  # 0 is safest on Windows to prevent multiprocessing fork issues
            collate_fn=collate_fn,
            pin_memory=torch.cuda.is_available(),
        )

        # Locate validation annotation file
        val_loader = None
        val_ann = None
        for cand in ["instances_val.json", "val.json", "val2017.json"]:
            if (ann_dir / cand).is_file():
                val_ann = ann_dir / cand
                break

        if val_ann:
            val_dataset = CarDDDataset(
                images_dir=str(img_dir),
                annotation_file=str(val_ann),
            )
            val_loader = DataLoader(
                val_dataset,
                batch_size=self.batch_size,
                shuffle=False,
                num_workers=0,
                collate_fn=collate_fn,
                pin_memory=torch.cuda.is_available(),
            )
            logger.info("Validation dataset loaded: %d samples", len(val_dataset))

        logger.info(
            "Training DataLoader initialized: %d samples, batch_size=%d",
            len(train_dataset),
            self.batch_size,
        )
        return train_loader, val_loader

    def train(self) -> str:
        """
        Run the complete model training pipeline.

        Returns:
            Path to the best saved model checkpoint.
        """
        logger.info("=" * 60)
        logger.info("Starting CarDD Faster R-CNN Training")
        logger.info("Device: %s", self.device)
        logger.info("Epochs: %d, Batch Size: %d, LR: %f", self.num_epochs, self.batch_size, self.learning_rate)
        logger.info("=" * 60)

        train_loader, val_loader = self.setup_data_loaders()

        # Construct model
        model = create_faster_rcnn_model(
            num_classes=NUM_DAMAGE_CLASSES,
            pretrained_backbone=self.pretrained,
            trainable_backbone_layers=3,
        )
        model.to(self.device)

        # Optimizer: only optimize parameters with requires_grad=True
        params = [p for p in model.parameters() if p.requires_grad]
        optimizer = torch.optim.SGD(
            params,
            lr=self.learning_rate,
            momentum=0.9,
            weight_decay=self.weight_decay,
        )

        # StepLR: decay learning rate by 0.1 every 5 epochs
        lr_scheduler = torch.optim.lr_scheduler.StepLR(
            optimizer,
            step_size=max(1, self.num_epochs // 3),
            gamma=0.1,
        )

        best_loss = float("inf")
        best_checkpoint_path = str(self.output_dir / "cardd_faster_rcnn_best.pth")

        for epoch in range(1, self.num_epochs + 1):
            epoch_start = time.time()
            model.train()

            running_loss = 0.0
            num_batches = 0

            loss_components = {
                "loss_classifier": 0.0,
                "loss_box_reg": 0.0,
                "loss_objectness": 0.0,
                "loss_rpn_box_reg": 0.0,
            }

            for batch_idx, (images, targets) in enumerate(train_loader):
                # Move to compute device
                images = [img.to(self.device) for img in images]
                targets = [{k: v.to(self.device) for k, v in t.items()} for t in targets]

                # Forward pass (in train mode, Faster R-CNN returns dict of loss tensors)
                loss_dict = model(images, targets)
                total_loss = sum(loss for loss in loss_dict.values())

                if not torch.isfinite(total_loss):
                    logger.warning(
                        "Loss is non-finite (%.4f) at epoch %d, batch %d. Skipping step.",
                        total_loss.item(),
                        epoch,
                        batch_idx,
                    )
                    continue

                optimizer.zero_grad()
                total_loss.backward()

                # Gradient clipping to prevent exploding gradients
                torch.nn.utils.clip_grad_norm_(params, max_norm=10.0)
                optimizer.step()

                running_loss += total_loss.item()
                num_batches += 1

                for k, v in loss_dict.items():
                    if k in loss_components:
                        loss_components[k] += v.item()

            lr_scheduler.step()
            epoch_duration = time.time() - epoch_start
            avg_loss = (running_loss / num_batches) if num_batches > 0 else 0.0

            # Compute average component losses
            comp_str = ", ".join(
                f"{k}: {(v / max(1, num_batches)):.4f}"
                for k, v in loss_components.items()
            )

            logger.info(
                "Epoch [%d/%d] - Loss: %.4f (%s) - Time: %.1fs - LR: %.6f",
                epoch,
                self.num_epochs,
                avg_loss,
                comp_str,
                epoch_duration,
                optimizer.param_groups[0]["lr"],
            )

            metrics = {
                "train_loss": avg_loss,
                "epoch": epoch,
                "lr": optimizer.param_groups[0]["lr"],
            }

            # Save latest checkpoint
            latest_path = str(self.output_dir / "last_checkpoint.pth")
            save_checkpoint(
                model=model,
                optimizer=optimizer,
                epoch=epoch,
                metrics=metrics,
                filepath=latest_path,
                class_names=CARDD_CATEGORIES,
            )

            # Save best checkpoint
            if avg_loss < best_loss and avg_loss > 0.0:
                best_loss = avg_loss
                metrics["is_best"] = True
                save_checkpoint(
                    model=model,
                    optimizer=optimizer,
                    epoch=epoch,
                    metrics=metrics,
                    filepath=best_checkpoint_path,
                    class_names=CARDD_CATEGORIES,
                )
                logger.info("New best model saved with loss: %.4f", best_loss)

        logger.info("=" * 60)
        logger.info("Training complete! Best checkpoint: %s", best_checkpoint_path)
        logger.info("=" * 60)

        return best_checkpoint_path
