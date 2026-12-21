"""
Unit Tests for CarDD Dataset, Faster R-CNN Architecture, Severity Estimator, and Metrics.

Run with:
    python -m pytest tests/test_model_pipeline.py -v
"""

import os
import tempfile
from pathlib import Path

import numpy as np
import pytest
from PIL import Image

from app.dataset.cardd_dataset import (
    CARDD_CATEGORIES,
    CarDDDataset,
    create_sample_cardd_dataset,
    validate_cardd_directory,
)
from app.schemas.assessment import BoundingBox, DetectedDamage, Severity
from app.services.severity_estimator import ProvisionalSeverityEstimator
from training.evaluator import compute_ap, compute_iou
from training.visualizer import DamageVisualizer


class TestCarDDDataset:
    """Tests for CarDD dataset parsing and validation."""

    def test_validate_nonexistent_directory(self):
        """Should fail gracefully if directory does not exist."""
        is_valid, msg, info = validate_cardd_directory("nonexistent/path/cardd")
        assert is_valid is False
        assert "does not exist" in msg

    def test_sample_dataset_generation_and_validation(self):
        """Should generate and validate synthetic CarDD structure."""
        with tempfile.TemporaryDirectory() as tmp_dir:
            sample_dir = create_sample_cardd_dataset(tmp_dir, num_samples=6)
            is_valid, msg, info = validate_cardd_directory(sample_dir)

            assert is_valid is True
            assert info["has_train"] is True
            assert info["has_val"] is True

            # Load using CarDDDataset
            train_json = Path(sample_dir) / "annotations" / "instances_train.json"
            images_dir = Path(sample_dir) / "images"

            dataset = CarDDDataset(
                images_dir=str(images_dir),
                annotation_file=str(train_json),
            )
            assert len(dataset) == 4

            # Fetch one sample
            img, target = dataset[0]
            assert "boxes" in target
            assert "labels" in target
            assert "image_id" in target


class TestProvisionalSeverityEstimator:
    """Tests for heuristic severity estimation rules."""

    def test_empty_detections_return_unknown(self):
        """No detected damage should result in UNKNOWN severity."""
        sev, rationale, conf = ProvisionalSeverityEstimator.estimate_severity([])
        assert sev == Severity.UNKNOWN
        assert conf == 0.0

    def test_single_scratch_returns_minor(self):
        """Small surface scratch should be classified as MINOR."""
        scratch = DetectedDamage(
            category="scratch",
            confidence=0.85,
            box=BoundingBox(xmin=10, ymin=10, xmax=50, ymax=20),
            area_ratio=0.01,
            description="Superficial paint scratch",
        )
        sev, rationale, conf = ProvisionalSeverityEstimator.estimate_severity([scratch])
        assert sev == Severity.MINOR
        assert "Superficial damage" in rationale

    def test_dent_returns_moderate(self):
        """Body panel dent should be classified as MODERATE."""
        dent = DetectedDamage(
            category="dent",
            confidence=0.88,
            box=BoundingBox(xmin=100, ymin=100, xmax=250, ymax=220),
            area_ratio=0.06,
            description="Front bumper dent",
        )
        sev, rationale, conf = ProvisionalSeverityEstimator.estimate_severity([dent])
        assert sev == Severity.MODERATE

    def test_glass_shatter_returns_severe(self):
        """Shattered glass presents a structural safety risk (SEVERE)."""
        glass = DetectedDamage(
            category="glass shatter",
            confidence=0.91,
            box=BoundingBox(xmin=50, ymin=50, xmax=200, ymax=200),
            area_ratio=0.08,
            description="Windshield shattered",
        )
        sev, rationale, conf = ProvisionalSeverityEstimator.estimate_severity([glass])
        assert sev == Severity.SEVERE

    def test_glass_shatter_plus_dent_elevates_to_critical(self):
        """Combination of shattered glass and body deformation indicates violent impact (CRITICAL)."""
        glass = DetectedDamage(
            category="glass shatter",
            confidence=0.90,
            box=BoundingBox(xmin=50, ymin=50, xmax=200, ymax=200),
            area_ratio=0.05,
            description="Side window shattered",
        )
        dent = DetectedDamage(
            category="dent",
            confidence=0.87,
            box=BoundingBox(xmin=150, ymin=200, xmax=350, ymax=350),
            area_ratio=0.07,
            description="Door crushed/dented",
        )
        sev, rationale, conf = ProvisionalSeverityEstimator.estimate_severity([glass, dent])
        assert sev == Severity.CRITICAL
        assert "Structural hazard" in rationale

    def test_large_area_damage_elevates_to_severe(self):
        """Damage exceeding 15% of frame area should be escalated to SEVERE."""
        large_dent = DetectedDamage(
            category="dent",
            confidence=0.89,
            box=BoundingBox(xmin=50, ymin=50, xmax=550, ymax=450),
            area_ratio=0.22,  # 22% of total image
            description="Extensive quarter panel crushed",
        )
        sev, rationale, conf = ProvisionalSeverityEstimator.estimate_severity([large_dent])
        assert sev == Severity.SEVERE
        assert "Extensive impact zone" in rationale


class TestEvaluationMetrics:
    """Tests for IoU and Average Precision calculations."""

    def test_iou_identical_boxes(self):
        """Identical boxes should have IoU = 1.0."""
        b = np.array([10.0, 10.0, 50.0, 50.0])
        assert compute_iou(b, b) == pytest.approx(1.0)

    def test_iou_disjoint_boxes(self):
        """Completely disjoint boxes should have IoU = 0.0."""
        b1 = np.array([0.0, 0.0, 10.0, 10.0])
        b2 = np.array([20.0, 20.0, 30.0, 30.0])
        assert compute_iou(b1, b2) == pytest.approx(0.0)

    def test_iou_half_overlap(self):
        """Test partial overlap calculation."""
        b1 = np.array([0.0, 0.0, 20.0, 10.0])  # Area = 200
        b2 = np.array([10.0, 0.0, 30.0, 10.0])  # Area = 200, Inter = 100
        # Union = 200 + 200 - 100 = 300, IoU = 100/300 = 1/3
        assert compute_iou(b1, b2) == pytest.approx(1.0 / 3.0)

    def test_compute_ap_perfect(self):
        """Perfect precision at all recalls should have AP = 1.0."""
        recalls = np.array([0.2, 0.4, 0.6, 0.8, 1.0])
        precisions = np.array([1.0, 1.0, 1.0, 1.0, 1.0])
        assert compute_ap(recalls, precisions) == pytest.approx(1.0)

    def test_compute_ap_empty(self):
        """Empty inputs should have AP = 0.0."""
        assert compute_ap(np.array([]), np.array([])) == 0.0


class TestDamageVisualizer:
    """Tests for damage visualizer rendering."""

    def test_draw_detections_on_image(self):
        """Should draw boxes and return annotated image without crashing."""
        img = Image.new("RGB", (400, 300), color=(150, 150, 150))
        detections = [
            DetectedDamage(
                category="dent",
                confidence=0.88,
                box=BoundingBox(xmin=50, ymin=50, xmax=150, ymax=120),
                area_ratio=0.03,
                description="Door dent",
            )
        ]
        annotated = DamageVisualizer.draw_detections(
            image=img,
            detections=detections,
            severity=Severity.MODERATE,
            confidence=0.88,
        )
        assert isinstance(annotated, Image.Image)
        assert annotated.size == (400, 300)
