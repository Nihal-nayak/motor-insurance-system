"""
Torchvision Faster R-CNN with ResNet-50-FPN Backbone for Vehicle Damage Detection.

Architecture:
- Backbone: ResNet-50 with Feature Pyramid Network (FPN)
- Region Proposal Network (RPN) for proposing candidate damage regions
- Fast R-CNN classification & bounding box regression head
- Modified classification head: 7 classes (1 background + 6 CarDD damage categories)

Pretrained weights:
- Transfer learning: Initialized from COCO pretrained weights
  (torchvision.models.detection.FasterRCNN_ResNet50_FPN_Weights.DEFAULT)
- The final classification and box regression layers are replaced to match CarDD damage classes.

Licensing:
- Torchvision models are licensed under the standard BSD-3-Clause license, fully
  permissive for internal enterprise and production use.
"""

import logging
import os
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

from app.dataset.cardd_dataset import CARDD_CATEGORIES

logger = logging.getLogger(__name__)

# 7 total classes: class 0 is __background__, classes 1..6 are CarDD categories
NUM_DAMAGE_CLASSES = len(CARDD_CATEGORIES) + 1

# Lazy import check for PyTorch and Torchvision
try:
    import torch
    import torch.nn as nn
    from torchvision.models import ResNet50_Weights
    from torchvision.models.detection import (
        FasterRCNN,
        FasterRCNN_ResNet50_FPN_Weights,
        fasterrcnn_resnet50_fpn,
    )
    from torchvision.models.detection.faster_rcnn import FastRCNNPredictor
    TORCH_AVAILABLE = True
except ImportError:
    torch = None
    nn = None
    FasterRCNN = Any
    TORCH_AVAILABLE = False


def check_torch_available():
    """Raise actionable error if PyTorch is not installed."""
    if not TORCH_AVAILABLE:
        raise ImportError(
            "PyTorch and Torchvision are required for this operation. "
            "Install them with: pip install torch torchvision\n"
            "For CUDA GPU support: pip install torch torchvision --index-url https://download.pytorch.org/whl/cu124"
        )


def get_device(requested: str = "auto"):
    """
    Select the appropriate torch device based on configuration and hardware availability.

    Args:
        requested: 'auto', 'cuda', or 'cpu'.

    Returns:
        torch.device instance.
    """
    check_torch_available()

    if requested == "cuda" and torch.cuda.is_available():
        device = torch.device("cuda")
        logger.info("Using GPU: %s", torch.cuda.get_device_name(0))
    elif requested == "cpu":
        device = torch.device("cpu")
        logger.info("Using CPU as requested")
    else:  # auto
        if torch.cuda.is_available():
            device = torch.device("cuda")
            logger.info(
                "CUDA detected. Using GPU: %s (Memory: %.1f GB)",
                torch.cuda.get_device_name(0),
                torch.cuda.get_device_properties(0).total_memory / (1024**3),
            )
        else:
            device = torch.device("cpu")
            logger.info("CUDA not available. Falling back to CPU for inference/training.")
    return device


def create_faster_rcnn_model(
    num_classes: int = NUM_DAMAGE_CLASSES,
    pretrained_backbone: bool = True,
    trainable_backbone_layers: int = 3,
):
    """
    Construct a Faster R-CNN model with a ResNet-50-FPN backbone tailored for CarDD.

    Args:
        num_classes: Total number of classes including background (default 7).
        pretrained_backbone: Whether to use COCO-pretrained weights for transfer learning.
        trainable_backbone_layers: Number of trainable ResNet layers (0 to 5, default 3).

    Returns:
        Configured FasterRCNN model.
    """
    check_torch_available()

    weights = (
        FasterRCNN_ResNet50_FPN_Weights.DEFAULT
        if pretrained_backbone
        else None
    )
    weights_backbone = (
        ResNet50_Weights.DEFAULT
        if pretrained_backbone
        else None
    )

    logger.info(
        "Initializing Faster R-CNN (ResNet-50-FPN, pretrained=%s, num_classes=%d)",
        pretrained_backbone,
        num_classes,
    )

    # Load base Faster R-CNN model
    model = fasterrcnn_resnet50_fpn(
        weights=weights,
        weights_backbone=weights_backbone,
        trainable_backbone_layers=trainable_backbone_layers,
    )

    # Get input feature dimension for the box predictor
    in_features = model.roi_heads.box_predictor.cls_score.in_features

    # Replace the classification and box regression head with our custom predictor
    model.roi_heads.box_predictor = FastRCNNPredictor(
        in_channels=in_features,
        num_classes=num_classes,
    )

    return model


def save_checkpoint(
    model: Any,
    optimizer: Any,
    epoch: int,
    metrics: Dict[str, Any],
    filepath: str,
    class_names: Optional[Dict[int, str]] = None,
) -> str:
    """
    Save a model checkpoint with full training metadata.

    Args:
        model: PyTorch model.
        optimizer: Optional optimizer state.
        epoch: Current training epoch.
        metrics: Evaluation metrics dictionary (mAP, loss, etc.).
        filepath: Target destination file (.pth).
        class_names: Mapping of class index to name.

    Returns:
        Absolute path to saved checkpoint.
    """
    check_torch_available()

    dest = Path(filepath)
    dest.parent.mkdir(parents=True, exist_ok=True)

    checkpoint = {
        "epoch": epoch,
        "model_architecture": "fasterrcnn_resnet50_fpn",
        "num_classes": NUM_DAMAGE_CLASSES,
        "class_names": class_names or CARDD_CATEGORIES,
        "model_state_dict": model.state_dict(),
        "optimizer_state_dict": optimizer.state_dict() if optimizer else None,
        "metrics": metrics,
        "pytorch_version": torch.__version__,
    }

    torch.save(checkpoint, dest)
    logger.info("Saved model checkpoint to: %s (epoch %d)", dest.resolve(), epoch)
    return str(dest.resolve())


def load_model_from_checkpoint(
    checkpoint_path: str,
    device: Any = None,
    num_classes: int = NUM_DAMAGE_CLASSES,
) -> Tuple[Any, Dict[str, Any]]:
    """
    Load a Faster R-CNN model from a saved checkpoint file.

    Handles both:
    1. Full checkpoint dictionary (containing model_state_dict, epoch, metrics)
    2. Raw state_dict dictionary

    Args:
        checkpoint_path: Path to .pth checkpoint file.
        device: Device to place the model on (default: auto).
        num_classes: Number of output classes.

    Returns:
        Tuple of (model, metadata_dict).
    """
    check_torch_available()

    path = Path(checkpoint_path)
    if not path.is_file():
        raise FileNotFoundError(f"Checkpoint file not found: {checkpoint_path}")

    if device is None:
        device = get_device("auto")

    # Construct the model structure
    model = create_faster_rcnn_model(
        num_classes=num_classes,
        pretrained_backbone=False,
    )

    logger.info("Loading checkpoint weights from %s onto %s", path, device)
    checkpoint = torch.load(path, map_location=device, weights_only=False)

    metadata: Dict[str, Any] = {}
    if isinstance(checkpoint, dict) and "model_state_dict" in checkpoint:
        model.load_state_dict(checkpoint["model_state_dict"])
        metadata = {
            "epoch": checkpoint.get("epoch", 0),
            "metrics": checkpoint.get("metrics", {}),
            "class_names": checkpoint.get("class_names", CARDD_CATEGORIES),
            "architecture": checkpoint.get("model_architecture", "fasterrcnn_resnet50_fpn"),
        }
    elif isinstance(checkpoint, dict):
        # Raw state dict
        model.load_state_dict(checkpoint)
        metadata = {"class_names": CARDD_CATEGORIES}
    else:
        raise ValueError(f"Unrecognized checkpoint format in {checkpoint_path}")

    model.to(device)
    model.eval()
    logger.info("Model loaded and placed in evaluation mode.")
    return model, metadata
