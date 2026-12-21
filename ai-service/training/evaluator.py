"""
CarDD Vehicle Damage Detection Model Evaluator.

Calculates actual, un-fabricated object detection metrics:
- Precision
- Recall
- mAP@50 (IoU threshold = 0.50)
- mAP@75 (IoU threshold = 0.75)
- mAP@50:95 (Standard COCO metric across 10 IoU thresholds: 0.50 to 0.95 with step 0.05)
- Per-class performance breakdowns for all 6 CarDD damage categories

Implementation follows the official VOC / COCO all-point interpolated
Average Precision standard.
"""

import json
import logging
from pathlib import Path
from typing import Any, Dict, List, Optional, Tuple

import numpy as np

from app.dataset.cardd_dataset import (
    CARDD_CATEGORIES,
    CarDDDataset,
    collate_fn,
    validate_cardd_directory,
)
from app.models.faster_rcnn import get_device, load_model_from_checkpoint

logger = logging.getLogger(__name__)


def compute_iou(box1: np.ndarray, box2: np.ndarray) -> float:
    """
    Compute Intersection over Union (IoU) of two bounding boxes in [x1, y1, x2, y2] format.
    """
    x1 = max(box1[0], box2[0])
    y1 = max(box1[1], box2[1])
    x2 = min(box1[2], box2[2])
    y2 = min(box1[3], box2[3])

    inter_w = max(0.0, x2 - x1)
    inter_h = max(0.0, y2 - y1)
    inter_area = inter_w * inter_h

    area1 = max(0.0, (box1[2] - box1[0]) * (box1[3] - box1[1]))
    area2 = max(0.0, (box2[2] - box2[0]) * (box2[3] - box2[1]))
    union_area = area1 + area2 - inter_area

    if union_area <= 0.0:
        return 0.0
    return inter_area / union_area


def compute_ap(recalls: np.ndarray, precisions: np.ndarray) -> float:
    """
    Compute Average Precision (AP) using standard continuous (all-point) interpolation.
    """
    if len(recalls) == 0 or len(precisions) == 0:
        return 0.0

    # Append sentinel values at ends
    mrec = np.concatenate(([0.0], recalls, [1.0]))
    mpre = np.concatenate(([0.0], precisions, [0.0]))

    # Compute maximum precision envelope from right to left
    for i in range(len(mpre) - 2, -1, -1):
        mpre[i] = max(mpre[i], mpre[i + 1])

    # Find points where recall changes
    i = np.where(mrec[1:] != mrec[:-1])[0]

    # Sum area under envelope curve: AP = sum (r_i - r_{i-1}) * p_i
    ap = float(np.sum((mrec[i + 1] - mrec[i]) * mpre[i + 1]))
    return ap


class CarDDEvaluator:
    """
    Evaluator for measuring Faster R-CNN damage detection performance on CarDD.
    """

    # Lazy import check for PyTorch
try:
    import torch
    TORCH_AVAILABLE = True
except ImportError:
    torch = None
    TORCH_AVAILABLE = False


def check_torch_available():
    """Raise actionable error if PyTorch is not installed."""
    if not TORCH_AVAILABLE:
        raise ImportError(
            "PyTorch is required for model evaluation. "
            "Install with: pip install torch torchvision"
        )


class CarDDEvaluator:
    """
    Evaluator for measuring Faster R-CNN damage detection performance on CarDD.
    """

    # 10 IoU thresholds for standard COCO mAP@[50:95]
    IOU_THRESHOLDS = [0.50, 0.55, 0.60, 0.65, 0.70, 0.75, 0.80, 0.85, 0.90, 0.95]

    def __init__(
        self,
        checkpoint_path: str,
        data_dir: str,
        split: str = "val",
        device: str = "auto",
        confidence_threshold: float = 0.05,
    ):
        check_torch_available()
        self.checkpoint_path = Path(checkpoint_path)
        self.data_dir = Path(data_dir)
        self.split = split
        self.confidence_threshold = confidence_threshold

        if not self.checkpoint_path.is_file():
            raise FileNotFoundError(f"Model checkpoint not found: {self.checkpoint_path}")

        is_valid, msg, info = validate_cardd_directory(str(self.data_dir))
        if not is_valid:
            raise FileNotFoundError(f"Dataset directory validation failed: {msg}")
        self.dataset_info = info

        self.device = get_device(device)
        self.model, self.checkpoint_meta = load_model_from_checkpoint(
            str(self.checkpoint_path),
            device=self.device,
        )

    def load_dataset(self) -> CarDDDataset:
        """Load the evaluation dataset split."""
        ann_dir = Path(self.dataset_info["annotations_dir"])
        img_dir = Path(self.dataset_info["images_dir"])

        candidates = [
            f"instances_{self.split}.json",
            f"{self.split}.json",
            f"{self.split}2017.json",
        ]
        ann_file = None
        for cand in candidates:
            if (ann_dir / cand).is_file():
                ann_file = ann_dir / cand
                break

        if not ann_file:
            # Fall back to training json if val json is not available
            json_files = list(ann_dir.glob("*.json"))
            if json_files:
                ann_file = json_files[0]
                logger.warning(
                    "Split '%s' not found; falling back to '%s'",
                    self.split,
                    ann_file.name,
                )
            else:
                raise FileNotFoundError(f"No annotation JSON file found in {ann_dir}")

        return CarDDDataset(
            images_dir=str(img_dir),
            annotation_file=str(ann_file),
        )

    def evaluate(self) -> Dict[str, Any]:
        """
        Run inference over the evaluation split and calculate actual detection metrics.

        Returns:
            Dictionary containing:
                - mAP_50: float
                - mAP_75: float
                - mAP_50_95: float
                - mean_precision: float
                - mean_recall: float
                - per_class: Dict[str, Dict[str, float]]
                - num_evaluated_images: int
        """
        import torch

        dataset = self.load_dataset()
        logger.info(
            "Evaluating %s dataset (%d images) with model checkpoint '%s'",
            self.split,
            len(dataset),
            self.checkpoint_path.name,
        )

        self.model.eval()

        # Collect ground-truth and predictions per image
        all_gt_boxes_by_image: List[np.ndarray] = []
        all_gt_labels_by_image: List[np.ndarray] = []

        all_pred_boxes_by_image: List[np.ndarray] = []
        all_pred_labels_by_image: List[np.ndarray] = []
        all_pred_scores_by_image: List[np.ndarray] = []

        with torch.no_grad():
            for idx in range(len(dataset)):
                img_tensor, target = dataset[idx]

                # Ground truth
                gt_boxes = target["boxes"].cpu().numpy()
                gt_labels = target["labels"].cpu().numpy()

                all_gt_boxes_by_image.append(gt_boxes)
                all_gt_labels_by_image.append(gt_labels)

                # Inference
                img_input = img_tensor.unsqueeze(0).to(self.device)
                outputs = self.model(img_input)

                out = outputs[0]
                p_boxes = out["boxes"].cpu().numpy()
                p_labels = out["labels"].cpu().numpy()
                p_scores = out["scores"].cpu().numpy()

                # Filter by confidence threshold
                keep = p_scores >= self.confidence_threshold
                all_pred_boxes_by_image.append(p_boxes[keep])
                all_pred_labels_by_image.append(p_labels[keep])
                all_pred_scores_by_image.append(p_scores[keep])

        # Compute per-class and overall metrics across IoU thresholds
        per_class_results: Dict[str, Dict[str, float]] = {}
        all_ap_50: List[float] = []
        all_ap_75: List[float] = []
        all_ap_50_95: List[float] = []
        all_precisions_50: List[float] = []
        all_recalls_50: List[float] = []

        num_images = len(dataset)

        for cat_id, cat_name in CARDD_CATEGORIES.items():
            # Count total ground truth instances of this class
            n_gt_class = sum(
                int(np.sum(labels == cat_id)) for labels in all_gt_labels_by_image
            )

            # Gather all predictions of this class across all images
            pred_list: List[Tuple[float, int, np.ndarray]] = []  # (score, img_idx, box)
            for img_idx in range(num_images):
                p_boxes = all_pred_boxes_by_image[img_idx]
                p_labels = all_pred_labels_by_image[img_idx]
                p_scores = all_pred_scores_by_image[img_idx]

                mask = p_labels == cat_id
                for b, s in zip(p_boxes[mask], p_scores[mask]):
                    pred_list.append((float(s), img_idx, b))

            # Sort predictions descending by score
            pred_list.sort(key=lambda x: x[0], reverse=True)
            n_preds = len(pred_list)

            if n_gt_class == 0:
                # No ground truth for this class
                per_class_results[cat_name] = {
                    "gt_count": 0,
                    "pred_count": n_preds,
                    "precision@50": 0.0,
                    "recall@50": 0.0,
                    "AP@50": 0.0,
                    "AP@75": 0.0,
                    "AP@50:95": 0.0,
                }
                continue

            # Compute AP at each IoU threshold
            ap_by_iou: Dict[float, float] = {}
            prec_at_50 = 0.0
            rec_at_50 = 0.0

            for iou_thresh in self.IOU_THRESHOLDS:
                tp = np.zeros(n_preds, dtype=np.float32)
                fp = np.zeros(n_preds, dtype=np.float32)

                # Track assigned GT boxes per image: img_idx -> set of matched gt indices
                matched_gt: Dict[int, set] = {i: set() for i in range(num_images)}

                for p_idx, (score, img_idx, p_box) in enumerate(pred_list):
                    gt_boxes = all_gt_boxes_by_image[img_idx]
                    gt_labels = all_gt_labels_by_image[img_idx]

                    best_iou = 0.0
                    best_gt_idx = -1

                    for g_idx, (g_box, g_lbl) in enumerate(zip(gt_boxes, gt_labels)):
                        if g_lbl != cat_id:
                            continue
                        iou_val = compute_iou(p_box, g_box)
                        if iou_val > best_iou:
                            best_iou = iou_val
                            best_gt_idx = g_idx

                    if best_iou >= iou_thresh and best_gt_idx not in matched_gt[img_idx]:
                        tp[p_idx] = 1.0
                        matched_gt[img_idx].add(best_gt_idx)
                    else:
                        fp[p_idx] = 1.0

                cum_tp = np.cumsum(tp)
                cum_fp = np.cumsum(fp)

                recalls = cum_tp / n_gt_class
                precisions = np.divide(
                    cum_tp,
                    (cum_tp + cum_fp),
                    out=np.zeros_like(cum_tp),
                    where=(cum_tp + cum_fp) != 0,
                )

                ap = compute_ap(recalls, precisions)
                ap_by_iou[iou_thresh] = ap

                if abs(iou_thresh - 0.50) < 1e-4:
                    prec_at_50 = float(precisions[-1]) if len(precisions) > 0 else 0.0
                    rec_at_50 = float(recalls[-1]) if len(recalls) > 0 else 0.0

            ap_50 = ap_by_iou[0.50]
            ap_75 = ap_by_iou.get(0.75, 0.0)
            ap_50_95 = float(np.mean(list(ap_by_iou.values())))

            all_ap_50.append(ap_50)
            all_ap_75.append(ap_75)
            all_ap_50_95.append(ap_50_95)
            all_precisions_50.append(prec_at_50)
            all_recalls_50.append(rec_at_50)

            per_class_results[cat_name] = {
                "gt_count": n_gt_class,
                "pred_count": n_preds,
                "precision@50": round(prec_at_50, 4),
                "recall@50": round(rec_at_50, 4),
                "AP@50": round(ap_50, 4),
                "AP@75": round(ap_75, 4),
                "AP@50:95": round(ap_50_95, 4),
            }

        mean_ap_50 = float(np.mean(all_ap_50)) if all_ap_50 else 0.0
        mean_ap_75 = float(np.mean(all_ap_75)) if all_ap_75 else 0.0
        mean_ap_50_95 = float(np.mean(all_ap_50_95)) if all_ap_50_95 else 0.0
        mean_precision = float(np.mean(all_precisions_50)) if all_precisions_50 else 0.0
        mean_recall = float(np.mean(all_recalls_50)) if all_recalls_50 else 0.0

        summary = {
            "checkpoint": str(self.checkpoint_path.resolve()),
            "split": self.split,
            "num_evaluated_images": num_images,
            "mAP@50": round(mean_ap_50, 4),
            "mAP@75": round(mean_ap_75, 4),
            "mAP@50:95": round(mean_ap_50_95, 4),
            "mean_precision@50": round(mean_precision, 4),
            "mean_recall@50": round(mean_recall, 4),
            "per_class": per_class_results,
        }

        return summary

    def format_report(self, summary: Dict[str, Any]) -> str:
        """
        Format the evaluation metrics summary as a clean table string.
        """
        lines = []
        lines.append("=" * 78)
        lines.append(f"  CarDD Faster R-CNN Evaluation Report - Split: {summary['split']}")
        lines.append("=" * 78)
        lines.append(f"Checkpoint: {summary['checkpoint']}")
        lines.append(f"Evaluated Images: {summary['num_evaluated_images']}")
        lines.append("-" * 78)
        lines.append(
            f"{'Category':<15} | {'GT':<5} | {'Pred':<5} | {'Prec@50':<8} | {'Rec@50':<8} | {'AP@50':<8} | {'AP@50:95':<8}"
        )
        lines.append("-" * 78)

        for cat_name, metrics in summary["per_class"].items():
            lines.append(
                f"{cat_name:<15} | {metrics['gt_count']:<5} | {metrics['pred_count']:<5} | "
                f"{metrics['precision@50']:<8.4f} | {metrics['recall@50']:<8.4f} | "
                f"{metrics['AP@50']:<8.4f} | {metrics['AP@50:95']:<8.4f}"
            )

        lines.append("-" * 78)
        lines.append(
            f"{'OVERALL (mAP)':<15} | {'-':<5} | {'-':<5} | "
            f"{summary['mean_precision@50']:<8.4f} | {summary['mean_recall@50']:<8.4f} | "
            f"{summary['mAP@50']:<8.4f} | {summary['mAP@50:95']:<8.4f}"
        )
        lines.append("=" * 78)
        lines.append(
            f"Summary Metrics: mAP@50={summary['mAP@50']:.4f}, "
            f"mAP@75={summary['mAP@75']:.4f}, "
            f"mAP@50:95={summary['mAP@50:95']:.4f}"
        )
        lines.append("=" * 78)
        return "\n".join(lines)
