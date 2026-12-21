"""
Unit tests for assess_damage pipeline and workflow provider integration.
"""

import io
from unittest.mock import MagicMock, patch
from PIL import Image

from app.schemas.assessment import (
    AssessmentStatus,
    BoundingBox,
    DetectedComponent,
    DetectedDamage,
    Severity,
)
from app.services.damage_detector import assess_damage


def _create_jpeg_bytes() -> bytes:
    img = Image.new("RGB", (200, 200), color=(100, 100, 100))
    buf = io.BytesIO()
    img.save(buf, format="JPEG")
    return buf.getvalue()


class TestDamageDetectorIntegration:
    """Unit tests for the assess_damage orchestrator."""

    def test_invalid_image_bytes(self):
        """Corrupted image bytes should return IMAGE_INVALID status."""
        resp = assess_damage(b"not an image")
        assert resp.assessment_status == AssessmentStatus.IMAGE_INVALID
        assert resp.severity == Severity.UNKNOWN
        assert resp.confidence == 0.0

    def test_unconfigured_model_and_provider(self, monkeypatch):
        """When neither local checkpoint nor Roboflow is available, returns MODEL_NOT_CONFIGURED."""
        monkeypatch.setenv("ROBOFLOW_API_KEY", "")
        monkeypatch.setenv("ROBOFLOW_MODEL_ID", "")
        monkeypatch.setenv("ROBOFLOW_WORKFLOW_ID", "")

        from app.models.model_loader import damage_model
        monkeypatch.setattr(damage_model, "_is_loaded", False)

        jpeg_bytes = _create_jpeg_bytes()
        resp = assess_damage(jpeg_bytes)

        assert resp.assessment_status == AssessmentStatus.MODEL_NOT_CONFIGURED
        assert resp.severity == Severity.UNKNOWN
        assert resp.confidence == 0.0
        assert "MODEL_NOT_CONFIGURED" in resp.findings

    def test_roboflow_workflow_success_flow(self, monkeypatch):
        """When Roboflow workflow returns damage classes like Bonnet-Damage and Front-Bumper-Damage,
        response is COMPLETED, severity is estimated properly, and components match."""
        mock_damages = [
            DetectedDamage(
                category="Bonnet-Damage",
                confidence=0.91,
                box=BoundingBox(xmin=50.0, ymin=50.0, xmax=150.0, ymax=150.0),
                area_ratio=0.05,
                description="Vehicle damage localized: Bonnet Damage",
            ),
            DetectedDamage(
                category="Front-Bumper-Damage",
                confidence=0.85,
                box=BoundingBox(xmin=30.0, ymin=150.0, xmax=170.0, ymax=190.0),
                area_ratio=0.04,
                description="Vehicle damage localized: Front Bumper Damage",
            ),
        ]
        mock_components = [
            DetectedComponent(
                component="Bonnet-Damage",
                confidence=0.91,
                description="Vehicle damage localized: Bonnet Damage",
            ),
            DetectedComponent(
                component="Front-Bumper-Damage",
                confidence=0.85,
                description="Vehicle damage localized: Front Bumper Damage",
            ),
        ]

        from app.models.model_loader import damage_model
        monkeypatch.setattr(damage_model, "_is_loaded", False)

        with patch("app.services.damage_detector._get_roboflow_provider") as mock_get:
            mock_rf = MagicMock()
            mock_rf.is_configured = True
            mock_rf.provider_name = "roboflow"
            mock_rf.model_name = "roboflow-workflow/nihalps-workspace/general-segmentation-api-2"
            mock_rf.detect_damage.return_value = (
                mock_damages,
                mock_components,
                0.91,
                {"workflow_id": "general-segmentation-api-2", "damage_count": 2},
            )
            mock_get.return_value = mock_rf

            jpeg_bytes = _create_jpeg_bytes()
            resp = assess_damage(jpeg_bytes)

            assert resp.assessment_status == AssessmentStatus.COMPLETED
            assert resp.provider == "roboflow"
            assert "general-segmentation-api-2" in resp.model_name
            assert resp.severity == Severity.MODERATE
            assert resp.confidence == 0.91
            assert len(resp.detected_damages) == 2
            assert len(resp.detected_components) == 2
            assert any(c.component == "Bonnet-Damage" for c in resp.detected_components)
            assert any(c.component == "Front-Bumper-Damage" for c in resp.detected_components)
            assert "Bonnet-Damage" in resp.findings
            assert any("Advisory Notice" in w for w in resp.warnings)

    def test_roboflow_empty_workflow_predictions(self, monkeypatch):
        """When workflow returns 0 damage detections, reports no damage and UNKNOWN severity."""
        from app.models.model_loader import damage_model
        monkeypatch.setattr(damage_model, "_is_loaded", False)

        with patch("app.services.damage_detector._get_roboflow_provider") as mock_get:
            mock_rf = MagicMock()
            mock_rf.is_configured = True
            mock_rf.provider_name = "roboflow"
            mock_rf.model_name = "roboflow-workflow/nihalps-workspace/general-segmentation-api-2"
            mock_rf.detect_damage.return_value = (
                [],
                [],
                0.0,
                {"workflow_id": "general-segmentation-api-2", "damage_count": 0},
            )
            mock_get.return_value = mock_rf

            jpeg_bytes = _create_jpeg_bytes()
            resp = assess_damage(jpeg_bytes)

            assert resp.assessment_status == AssessmentStatus.COMPLETED
            assert resp.severity == Severity.UNKNOWN
            assert resp.confidence == 0.0
            assert len(resp.detected_damages) == 0
            assert "no vehicle damage detected" in resp.findings.lower()

    def test_roboflow_provider_error_handling(self, monkeypatch):
        """When Roboflow raises RoboflowError, returns PROCESSING_FAILED honestly."""
        from app.services.roboflow_provider import RoboflowError
        from app.models.model_loader import damage_model
        monkeypatch.setattr(damage_model, "_is_loaded", False)

        with patch("app.services.damage_detector._get_roboflow_provider") as mock_get:
            mock_rf = MagicMock()
            mock_rf.is_configured = True
            mock_rf.provider_name = "roboflow"
            mock_rf.model_name = "roboflow-workflow/nihalps-workspace/general-segmentation-api-2"
            mock_rf.detect_damage.side_effect = RoboflowError("Authentication failed (401)")
            mock_get.return_value = mock_rf

            jpeg_bytes = _create_jpeg_bytes()
            resp = assess_damage(jpeg_bytes)

            assert resp.assessment_status == AssessmentStatus.PROCESSING_FAILED
            assert resp.confidence == 0.0
            assert any("Authentication failed (401)" in w for w in resp.warnings)
