"""
CarDD (Car Damage Detection) Dataset Parser and PyTorch Dataset.

Official CarDD dataset reference:
    Paper: "CarDD: A New Dataset for Vision-Based Car Damage Detection"
    Official website: https://cardd-ustc.github.io/
    GitHub: https://github.com/CarDD-USTC/CarDD

CarDD provides COCO-formatted annotations for 6 vehicle damage categories:
1. dent
2. scratch
3. crack
4. glass shatter
5. lamp broken
6. tire flat

IMPORTANT NOTE ON SEVERITY:
CarDD provides spatial damage category annotations (bounding boxes & segmentation masks).
It does NOT contain ground truth severity labels. Damage severity must be treated
as a separate advisory heuristic or independently validated component.

LICENSE & ACCESS NOTICE:
CarDD is released for non-commercial academic research by University of Science and
Technology of China (USTC). Users must request or download the dataset directly
from the authors' official links (https://cardd-ustc.github.io/).
Do not distribute or download from unverified third-party mirrors.
"""

import json
import logging
import os
from pathlib import Path
from typing import Any, Callable, Dict, List, Optional, Tuple

import numpy as np
from PIL import Image, ImageDraw

logger = logging.getLogger(__name__)

# Official 6 CarDD damage categories mapped to contiguous 1-based IDs.
# Class index 0 is reserved for '__background__' in Faster R-CNN.
CARDD_CATEGORIES: Dict[int, str] = {
    1: "dent",
    2: "scratch",
    3: "crack",
    4: "glass shatter",
    5: "lamp broken",
    6: "tire flat",
}

# Inverted mapping: name to class ID
CARDD_NAME_TO_ID: Dict[str, int] = {
    name: cat_id for cat_id, name in CARDD_CATEGORIES.items()
}

# Human-readable damage descriptions for claims adjusters
CARDD_CATEGORY_DESCRIPTIONS: Dict[str, str] = {
    "dent": "Depression or contour deformation on vehicle body panel",
    "scratch": "Surface abrasion, paint scuff, or clear-coat scratch",
    "crack": "Fracture or structural fissure in body panel, bumper, or assembly",
    "glass shatter": "Shattered, spiderwebbed, or punctured window/windshield glass",
    "lamp broken": "Fractured, shattered, or displaced headlight, taillight, or turn signal",
    "tire flat": "Deflated, punctured, or ruptured wheel tire",
}


def validate_cardd_directory(data_dir: str) -> Tuple[bool, str, Dict[str, Any]]:
    """
    Validate the structure and contents of a CarDD dataset directory.

    Expected layout:
        <data_dir>/
            annotations/
                instances_train.json (or train.json)
                instances_val.json (or val.json)
                instances_test.json (or test.json, optional)
            images/ (or train2017/, val2017/, test2017/)

    Returns:
        Tuple of (is_valid, message, info_dict)
    """
    path = Path(data_dir)
    if not path.exists():
        return False, (
            f"Dataset directory '{data_dir}' does not exist. "
            "Please obtain the official CarDD dataset from https://cardd-ustc.github.io/ "
            "and place it in the specified folder."
        ), {}

    # Look for annotations folder or direct json files
    ann_candidates = [
        path / "annotations",
        path / "CarDD_release" / "annotations",
        path,
    ]
    ann_dir = None
    for cand in ann_candidates:
        if cand.is_dir() and any(cand.glob("*.json")):
            ann_dir = cand
            break

    if not ann_dir:
        return False, (
            f"No annotation JSON files found under '{data_dir}'. "
            "Ensure CarDD annotations (e.g. instances_train.json) are present. "
            "See https://cardd-ustc.github.io/ for official dataset download."
        ), {}

    json_files = list(ann_dir.glob("*.json"))
    json_names = [f.name for f in json_files]

    # Look for image folders
    img_candidates = [
        path / "images",
        path / "CarDD_release" / "images",
        path / "train2017",
        path,
    ]
    img_dir = None
    for cand in img_candidates:
        if cand.is_dir() and any(cand.glob("*.jpg")) or any(cand.glob("*.png")):
            img_dir = cand
            break

    info = {
        "dataset_root": str(path.resolve()),
        "annotations_dir": str(ann_dir.resolve()),
        "annotation_files": json_names,
        "images_dir": str(img_dir.resolve()) if img_dir else "Not found",
        "has_train": any("train" in name.lower() for name in json_names),
        "has_val": any("val" in name.lower() for name in json_names),
        "has_test": any("test" in name.lower() for name in json_names),
    }

    if not info["has_train"]:
        return False, (
            f"No training annotation file (e.g. instances_train.json) found in {ann_dir}. "
            f"Found files: {json_names}"
        ), info

    return True, "CarDD dataset structure validated successfully.", info


def create_sample_cardd_dataset(target_dir: str, num_samples: int = 6) -> str:
    """
    Generate a miniature synthetic CarDD dataset layout for local testing and CI.
    Generates synthetic vehicle surface images with synthetic damage bounding boxes.

    Returns:
        Path to the generated sample dataset root directory.
    """
    root = Path(target_dir)
    images_dir = root / "images"
    ann_dir = root / "annotations"

    images_dir.mkdir(parents=True, exist_ok=True)
    ann_dir.mkdir(parents=True, exist_ok=True)

    images_info = []
    annotations_info = []
    ann_id = 1

    sample_categories = [
        {"id": 1, "name": "dent"},
        {"id": 2, "name": "scratch"},
        {"id": 3, "crack": "crack"},
        {"id": 4, "name": "glass shatter"},
        {"id": 5, "name": "lamp broken"},
        {"id": 6, "name": "tire flat"},
    ]

    for i in range(1, num_samples + 1):
        filename = f"sample_{i:04d}.jpg"
        filepath = images_dir / filename
        width, height = 640, 480

        # Create a synthetic vehicle panel image
        img = Image.new("RGB", (width, height), color=(140, 145, 150))
        draw = ImageDraw.Draw(img)

        # Draw vehicle body lines
        draw.line([(0, 360), (640, 360)], fill=(70, 75, 80), width=3)
        draw.line([(100, 100), (540, 100)], fill=(100, 105, 110), width=2)

        # Place 1-2 damage boxes
        cat_id = ((i - 1) % len(CARDD_CATEGORIES)) + 1
        bx = 100 + (i * 40) % 300
        by = 120 + (i * 30) % 200
        bw = 80 + (i * 10) % 100
        bh = 60 + (i * 10) % 80

        # Draw damage region
        draw.rectangle([bx, by, bx + bw, by + bh], outline=(200, 50, 50), width=2)
        img.save(filepath, format="JPEG", quality=90)

        images_info.append({
            "id": i,
            "file_name": filename,
            "width": width,
            "height": height,
        })

        annotations_info.append({
            "id": ann_id,
            "image_id": i,
            "category_id": cat_id,
            "bbox": [float(bx), float(by), float(bw), float(bh)],  # COCO [x, y, w, h]
            "area": float(bw * bh),
            "iscrowd": 0,
        })
        ann_id += 1

    # Split: first 4 train, rest val
    train_data = {
        "images": images_info[:4],
        "annotations": [a for a in annotations_info if a["image_id"] <= 4],
        "categories": sample_categories,
    }
    val_data = {
        "images": images_info[4:],
        "annotations": [a for a in annotations_info if a["image_id"] > 4],
        "categories": sample_categories,
    }

    with open(ann_dir / "instances_train.json", "w", encoding="utf-8") as f:
        json.dump(train_data, f, indent=2)

    with open(ann_dir / "instances_val.json", "w", encoding="utf-8") as f:
        json.dump(val_data, f, indent=2)

    logger.info("Sample CarDD dataset created at %s (%d images)", root, num_samples)
    return str(root)


class CarDDDataset:
    """
    PyTorch-compatible Dataset for loading CarDD vehicle damage images and annotations.

    Compatible with Torchvision Faster R-CNN detection training.
    Produces target dictionaries with:
        - 'boxes': FloatTensor of shape [N, 4] in [x1, y1, x2, y2] format
        - 'labels': Int64Tensor of shape [N] with 1-based class IDs (1..6)
        - 'image_id': Int64Tensor containing the unique image id
        - 'area': FloatTensor of shape [N] containing bounding box areas
        - 'iscrowd': UInt8Tensor of shape [N]
    """

    def __init__(
        self,
        images_dir: str,
        annotation_file: str,
        transforms: Optional[Callable] = None,
    ):
        """
        Initialize the dataset.

        Args:
            images_dir: Directory containing image files.
            annotation_file: Path to COCO-formatted JSON annotation file.
            transforms: Optional transform callable applied to (image, target).
        """
        self.images_dir = Path(images_dir)
        self.annotation_file = Path(annotation_file)
        self.transforms = transforms

        if not self.annotation_file.is_file():
            raise FileNotFoundError(f"Annotation file not found: {self.annotation_file}")

        with open(self.annotation_file, "r", encoding="utf-8") as f:
            self.coco_data = json.load(f)

        # Index images
        self.images = self.coco_data.get("images", [])
        self.image_id_to_index = {img["id"]: idx for idx, img in enumerate(self.images)}

        # Index annotations by image_id
        self.annotations_by_image: Dict[int, List[Dict]] = {}
        for ann in self.coco_data.get("annotations", []):
            img_id = ann["image_id"]
            if img_id not in self.annotations_by_image:
                self.annotations_by_image[img_id] = []
            self.annotations_by_image[img_id].append(ann)

        # Category mapping: map dataset category IDs to contiguous 1..6
        self.category_map: Dict[int, int] = {}
        for cat in self.coco_data.get("categories", []):
            c_name = cat.get("name", "").strip().lower()
            if c_name in CARDD_NAME_TO_ID:
                self.category_map[cat["id"]] = CARDD_NAME_TO_ID[c_name]
            elif cat["id"] in CARDD_CATEGORIES:
                self.category_map[cat["id"]] = cat["id"]

        logger.info(
            "Loaded CarDD dataset from %s: %d images, %d annotations",
            self.annotation_file.name,
            len(self.images),
            len(self.coco_data.get("annotations", [])),
        )

    def __len__(self) -> int:
        return len(self.images)

    def __getitem__(self, idx: int) -> Tuple[Any, Dict[str, Any]]:
        """
        Fetch a single image and its target bounding boxes and labels.
        """
        img_info = self.images[idx]
        img_id = img_info["id"]
        img_filename = img_info["file_name"]

        # Locate image file
        img_path = self.images_dir / img_filename
        if not img_path.is_file():
            # Try recursive find if flat path fails
            found = list(self.images_dir.glob(f"**/{img_filename}"))
            if found:
                img_path = found[0]
            else:
                raise FileNotFoundError(f"Image '{img_filename}' not found in {self.images_dir}")

        image = Image.open(img_path).convert("RGB")
        orig_w, orig_h = image.size

        # Extract annotations for this image
        raw_anns = self.annotations_by_image.get(img_id, [])

        boxes: List[List[float]] = []
        labels: List[int] = []
        areas: List[float] = []
        iscrowd: List[int] = []

        for ann in raw_anns:
            cat_id = ann.get("category_id")
            mapped_cat_id = self.category_map.get(cat_id, cat_id)

            # Ensure valid class ID (1..6)
            if mapped_cat_id not in CARDD_CATEGORIES:
                continue

            # COCO bbox format: [x, y, width, height]
            bbox = ann.get("bbox", [])
            if len(bbox) != 4:
                continue

            x, y, w, h = bbox
            x1 = max(0.0, float(x))
            y1 = max(0.0, float(y))
            x2 = min(float(orig_w), float(x + w))
            y2 = min(float(orig_h), float(y + h))

            # Filter out invalid / degenerate boxes
            if x2 <= x1 or y2 <= y1 or (x2 - x1) < 1.0 or (y2 - y1) < 1.0:
                continue

            boxes.append([x1, y1, x2, y2])
            labels.append(mapped_cat_id)
            areas.append(float((x2 - x1) * (y2 - y1)))
            iscrowd.append(int(ann.get("iscrowd", 0)))

        # Build target dictionary
        try:
            import torch

            if boxes:
                boxes_tensor = torch.as_tensor(boxes, dtype=torch.float32)
                labels_tensor = torch.as_tensor(labels, dtype=torch.int64)
                areas_tensor = torch.as_tensor(areas, dtype=torch.float32)
                iscrowd_tensor = torch.as_tensor(iscrowd, dtype=torch.uint8)
            else:
                boxes_tensor = torch.zeros((0, 4), dtype=torch.float32)
                labels_tensor = torch.zeros((0,), dtype=torch.int64)
                areas_tensor = torch.zeros((0,), dtype=torch.float32)
                iscrowd_tensor = torch.zeros((0,), dtype=torch.uint8)

            target = {
                "boxes": boxes_tensor,
                "labels": labels_tensor,
                "image_id": torch.tensor([img_id]),
                "area": areas_tensor,
                "iscrowd": iscrowd_tensor,
                "orig_size": torch.tensor([orig_h, orig_w]),
            }

            # Convert PIL Image to Tensor [C, H, W] in [0, 1]
            from torchvision.transforms import functional as F
            image_tensor = F.to_tensor(image)

            if self.transforms:
                image_tensor, target = self.transforms(image_tensor, target)

            return image_tensor, target

        except ImportError:
            # Fallback if PyTorch is not yet installed in local environment
            target = {
                "boxes": boxes,
                "labels": labels,
                "image_id": img_id,
                "area": areas,
                "iscrowd": iscrowd,
                "orig_size": (orig_h, orig_w),
            }
            return image, target


def collate_fn(batch):
    """
    Collate function for PyTorch DataLoader with variable number of boxes per image.
    """
    return tuple(zip(*batch))
