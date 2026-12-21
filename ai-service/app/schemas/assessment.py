"""
Pydantic schemas for the AI Vehicle Damage Assessment API.

Defines the structure of the JSON responses returned by:
- GET /health
- POST /api/v1/assess-damage
"""

from enum import Enum
from typing import List, Optional

from pydantic import BaseModel, ConfigDict, Field


class Severity(str, Enum):
    """
    Damage severity classification levels.

    Provisional advisory heuristic derived from detected damage categories,
    bounding box sizes, and compound multi-damage rules.

    MINOR    - Superficial damage (scratches, small scuffs, paint transfer).
    MODERATE - Panel damage, medium dents, lamp fractures, repairable parts.
    SEVERE   - Major structural damage, shattered glass, extensive panel deformation.
    CRITICAL - Multiple severe damages, severe collision impact, potential total loss.
    UNKNOWN  - Undetermined or insufficient confidence to assess severity reliably.
    """
    MINOR = "MINOR"
    MODERATE = "MODERATE"
    SEVERE = "SEVERE"
    CRITICAL = "CRITICAL"
    UNKNOWN = "UNKNOWN"


class AssessmentStatus(str, Enum):
    """
    Status of the AI assessment process.

    COMPLETED          - Model inference completed successfully and produced results.
    MODEL_NOT_CONFIGURED - No trained model weights are installed/configured.
    PROCESSING_FAILED  - An error occurred during image processing or inference.
    IMAGE_INVALID      - The uploaded file failed format/integrity validation.
    """
    COMPLETED = "COMPLETED"
    MODEL_NOT_CONFIGURED = "MODEL_NOT_CONFIGURED"
    PROCESSING_FAILED = "PROCESSING_FAILED"
    IMAGE_INVALID = "IMAGE_INVALID"


class BoundingBox(BaseModel):
    """Pixel coordinates of a detected damage region."""

    xmin: float = Field(..., description="Top-left X coordinate in pixels")
    ymin: float = Field(..., description="Top-left Y coordinate in pixels")
    xmax: float = Field(..., description="Bottom-right X coordinate in pixels")
    ymax: float = Field(..., description="Bottom-right Y coordinate in pixels")


class DetectedDamage(BaseModel):
    """Detailed damage detection instance with bounding box and category."""

    category: str = Field(..., description="CarDD damage category (dent, scratch, crack, etc.)")
    confidence: float = Field(..., ge=0.0, le=1.0, description="Detection confidence score")
    box: BoundingBox = Field(..., description="Bounding box pixel coordinates")
    area_ratio: float = Field(..., ge=0.0, le=1.0, description="Bounding box area / image area")
    description: str = Field(..., description="Human-readable damage description")


class DetectedComponent(BaseModel):
    """
    Damaged vehicle component or damage category.
    Maintained for backward compatibility with the Spring Boot backend DTO.
    """

    component: str = Field(..., description="Damaged component or damage category name")
    confidence: float = Field(..., ge=0.0, le=1.0, description="Detection confidence score")
    description: str = Field(..., description="Damage description")


class AssessmentResponse(BaseModel):
    """
    Complete AI damage assessment result.

    Returned by POST /api/v1/assess-damage and persisted in the
    Spring Boot database (damage_assessments table).
    """

    provider: str = Field(..., description="AI service provider name")
    model_name: str = Field(..., alias="modelName", description="Model identifier")
    model_version: str = Field(default="1.0.0", alias="modelVersion", description="Model version")
    severity: Severity = Field(..., description="Provisional overall damage severity")
    confidence: float = Field(..., ge=0.0, le=1.0, description="Overall assessment confidence")
    findings: str = Field(..., description="Human-readable assessment findings summary")
    detected_damages: List[DetectedDamage] = Field(
        default_factory=list,
        alias="detectedDamages",
        description="List of detected damage bounding boxes and categories"
    )
    detected_components: List[DetectedComponent] = Field(
        default_factory=list,
        alias="detectedComponents",
        description="List of detected components for Spring Boot compatibility"
    )
    assessment_status: AssessmentStatus = Field(
        ...,
        alias="assessmentStatus",
        description="Assessment processing status"
    )
    warnings: List[str] = Field(
        default_factory=list,
        description="Assessment warnings, caveats, and advisory notes"
    )

    model_config = ConfigDict(populate_by_name=True)


class HealthResponse(BaseModel):
    """Response schema for GET /health."""

    status: str = Field(..., description="Service operational status (UP/DOWN)")
    model_ready: bool = Field(..., alias="modelReady", description="Whether a trained model is loaded")
    model_name: str = Field(..., alias="modelName", description="Configured model identifier")
    model_version: str = Field(default="1.0.0", alias="modelVersion", description="Model version")
    provider: str = Field(..., description="AI service provider name")
    device: str = Field(default="cpu", description="Compute device currently used (cuda/cpu)")

    model_config = ConfigDict(populate_by_name=True)


class ErrorResponse(BaseModel):
    """Standard error response schema."""

    error: str = Field(..., description="Error category or type")
    message: str = Field(..., description="Detailed error explanation")
