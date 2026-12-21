"""
Unit tests for the Roboflow general-segmentation-api-2 hosted workflow provider.

Tests:
1. Provider configuration detection (general-segmentation-api-2)
2. Workflow output normalization across varied classes:
   - Bonnet-Damage
   - Doorouter-Damage
   - Fender-Damage
   - Front-Bumper-Damage
   - Front-Windscreen-Damage
   - Any custom classes
3. Segmentation polygon bounding-box extraction
4. Visualization output detection (reference preserved in metadata)
5. Empty predictions handling (returns empty list and 0.0 confidence)
6. Missing credentials and error handling
"""

import pytest
from app.services.roboflow_provider import (
    RoboflowError,
    RoboflowProvider,
    _format_class_name,
    _generate_description,
)


class TestRoboflowWorkflowProviderV2:
    """Unit tests for RoboflowProvider with general-segmentation-api-2 workflow."""

    def test_unconfigured_provider(self, monkeypatch):
        """When API key is empty, provider reports not configured."""
        monkeypatch.setenv("ROBOFLOW_API_KEY", "")
        monkeypatch.setenv("ROBOFLOW_WORKFLOW_ID", "")
        monkeypatch.setenv("ROBOFLOW_MODEL_ID", "")

        provider = RoboflowProvider()
        assert provider.is_configured is False
        assert "unconfigured" in provider.model_name

        with pytest.raises(RoboflowError, match="not configured"):
            provider.detect_damage(b"fake_image_bytes", 100, 100)

    def test_configured_workflow_provider(self, monkeypatch):
        """When API key and workflow ID are provided, reports configured as workflow."""
        monkeypatch.setenv("ROBOFLOW_API_KEY", "rf_private_key_abc")
        monkeypatch.setenv("ROBOFLOW_WORKSPACE", "nihalps-workspace")
        monkeypatch.setenv("ROBOFLOW_WORKFLOW_ID", "general-segmentation-api-2")

        provider = RoboflowProvider()
        assert provider.is_configured is True
        assert provider.is_workflow is True
        assert provider.provider_name == "roboflow"
        assert "roboflow-workflow/nihalps-workspace/general-segmentation-api-2" == provider.model_name

    def test_accepts_all_workflow_damage_classes(self, monkeypatch):
        """CRITICAL: Must accept all classes returned by general-segmentation-api-2,
        including Bonnet-Damage, Doorouter-Damage, Fender-Damage, Front-Bumper-Damage,
        and Front-Windscreen-Damage without rejecting unfamiliar names."""
        monkeypatch.setenv("ROBOFLOW_API_KEY", "rf_test")
        monkeypatch.setenv("ROBOFLOW_WORKSPACE", "nihalps-workspace")
        monkeypatch.setenv("ROBOFLOW_WORKFLOW_ID", "general-segmentation-api-2")

        provider = RoboflowProvider()

        workflow_output = {
            "outputs": [
                {
                    "predictions": [
                        {
                            "class": "Bonnet-Damage",
                            "confidence": 0.925,
                            "x": 300.0,
                            "y": 150.0,
                            "width": 140.0,
                            "height": 90.0,
                        },
                        {
                            "class": "Front-Bumper-Damage",
                            "confidence": 0.880,
                            "x": 300.0,
                            "y": 400.0,
                            "width": 200.0,
                            "height": 70.0,
                        },
                        {
                            "class": "Front-Windscreen-Damage",
                            "confidence": 0.765,
                            "x": 300.0,
                            "y": 100.0,
                            "width": 120.0,
                            "height": 50.0,
                        },
                        {
                            "class": "Doorouter-Damage",
                            "confidence": 0.840,
                            "x": 100.0,
                            "y": 250.0,
                            "width": 80.0,
                            "height": 110.0,
                        },
                        {
                            "class": "Fender-Damage",
                            "confidence": 0.810,
                            "x": 500.0,
                            "y": 250.0,
                            "width": 90.0,
                            "height": 80.0,
                        },
                    ]
                }
            ]
        }

        damages, components, top_conf, meta = provider._parse_workflow_output(
            workflow_output, image_width=800, image_height=600
        )

        # All 5 classes must be accepted!
        assert len(damages) == 5
        assert len(components) == 5
        assert top_conf == 0.925

        cats = [d.category for d in damages]
        assert "Bonnet-Damage" in cats
        assert "Front-Bumper-Damage" in cats
        assert "Front-Windscreen-Damage" in cats
        assert "Doorouter-Damage" in cats
        assert "Fender-Damage" in cats

        # Check description generation
        d_bonnet = next(d for d in damages if d.category == "Bonnet-Damage")
        assert "Bonnet Damage" in d_bonnet.description

    def test_segmentation_polygon_points_extraction(self, monkeypatch):
        """When workflow output includes segmentation polygon points,
        bounding box is computed from polygon extrema without fabricating data."""
        monkeypatch.setenv("ROBOFLOW_API_KEY", "rf_test")
        monkeypatch.setenv("ROBOFLOW_WORKSPACE", "nihalps-workspace")
        monkeypatch.setenv("ROBOFLOW_WORKFLOW_ID", "general-segmentation-api-2")

        provider = RoboflowProvider()

        workflow_output = [
            {
                "predictions": [
                    {
                        "class": "Front-Bumper-Damage",
                        "confidence": 0.895,
                        "points": [
                            {"x": 150.0, "y": 250.0},
                            {"x": 350.0, "y": 240.0},
                            {"x": 360.0, "y": 320.0},
                            {"x": 140.0, "y": 310.0},
                        ],
                    }
                ]
            }
        ]

        damages, components, top_conf, _ = provider._parse_workflow_output(
            workflow_output, image_width=800, image_height=600
        )

        assert len(damages) == 1
        d = damages[0]
        assert d.category == "Front-Bumper-Damage"
        assert d.confidence == 0.895
        assert d.box.xmin == 140.0
        assert d.box.ymin == 240.0
        assert d.box.xmax == 360.0
        assert d.box.ymax == 320.0
        assert "segmentation polygon" in d.description

    def test_empty_predictions_handling(self, monkeypatch):
        """When no objects are detected, returns empty list and 0.0 top confidence."""
        monkeypatch.setenv("ROBOFLOW_API_KEY", "rf_test")
        monkeypatch.setenv("ROBOFLOW_WORKSPACE", "nihalps-workspace")
        monkeypatch.setenv("ROBOFLOW_WORKFLOW_ID", "general-segmentation-api-2")

        provider = RoboflowProvider()

        damages, components, top_conf, meta = provider._parse_workflow_output(
            {"outputs": [{"predictions": []}]}, image_width=640, image_height=480
        )

        assert len(damages) == 0
        assert len(components) == 0
        assert top_conf == 0.0
        assert meta["damage_count"] == 0

    def test_visualization_reference_captured(self, monkeypatch):
        """When workflow returns an annotated visualization image, captures reference."""
        monkeypatch.setenv("ROBOFLOW_API_KEY", "rf_test")
        monkeypatch.setenv("ROBOFLOW_WORKSPACE", "nihalps-workspace")
        monkeypatch.setenv("ROBOFLOW_WORKFLOW_ID", "general-segmentation-api-2")

        provider = RoboflowProvider()

        workflow_output = {
            "outputs": [
                {
                    "predictions": [
                        {
                            "class": "Fender-Damage",
                            "confidence": 0.85,
                            "x": 100.0,
                            "y": 100.0,
                            "width": 50.0,
                            "height": 50.0,
                        }
                    ],
                    "visualization": {
                        "type": "url",
                        "value": "https://storage.googleapis.com/roboflow/annotated_123.jpg",
                    },
                }
            ]
        }

        damages, components, top_conf, meta = provider._parse_workflow_output(
            workflow_output, image_width=640, image_height=480
        )

        assert len(damages) == 1
        assert meta["annotated_image_available"] is True
        assert "https://storage.googleapis.com/roboflow/annotated_123.jpg" in meta["visualization_reference"]
