"""
FastAPI application entry point for the AI Vehicle Damage Assessment Service.

Receives vehicle damage photographs from the Spring Boot backend
and returns structured damage detection bounding boxes, categories,
and provisional severity estimates.

Start the server with:
    uvicorn app.main:app --host 0.0.0.0 --port 8000 --reload
"""

import logging
from contextlib import asynccontextmanager

from fastapi import FastAPI, File, HTTPException, UploadFile
from fastapi.responses import JSONResponse

from app.config import settings
from app.models.model_loader import damage_model
from app.schemas.assessment import (
    AssessmentResponse,
    ErrorResponse,
    HealthResponse,
)
from app.services.damage_detector import assess_damage

# Configure logging
logging.basicConfig(
    level=getattr(logging, settings.log_level.upper(), logging.INFO),
    format="%(asctime)s [%(levelname)s] %(name)s: %(message)s",
)
logger = logging.getLogger(__name__)

# Max upload limit (in bytes)
MAX_FILE_SIZE = settings.max_image_size_mb * 1024 * 1024

# Allowed MIME types for uploaded damage images
ALLOWED_CONTENT_TYPES = {"image/jpeg", "image/png"}


@asynccontextmanager
async def lifespan(application: FastAPI):
    """
    Application startup and shutdown lifecycle handler.
    Attempts to load the Faster R-CNN model weights on startup.
    """
    # Startup
    logger.info("Initializing AI Vehicle Damage Assessment Service")
    logger.info("Provider: %s", settings.model_provider)
    logger.info("Model: %s (v%s)", settings.model_name, settings.model_version)

    model_loaded = damage_model.load()
    from app.services.damage_detector import _get_roboflow_provider
    roboflow = _get_roboflow_provider()

    if model_loaded:
        logger.info(
            "Vehicle damage detection model loaded successfully on %s",
            damage_model.device_name,
        )
    elif roboflow.is_configured:
        logger.info(
            "Roboflow external AI provider configured: model=%s",
            roboflow.model_name,
        )
    else:
        logger.warning(
            "No trained local model loaded and Roboflow external provider not configured. "
            "Service is running in MODEL_NOT_CONFIGURED mode. "
            "Assessments will return MODEL_NOT_CONFIGURED status. "
            "Configure ROBOFLOW_API_KEY + ROBOFLOW_MODEL_ID for cloud inference, "
            "or train a local model per README.md."
        )

    yield

    # Shutdown
    logger.info("Shutting down AI Vehicle Damage Assessment Service")


# Create FastAPI application
app = FastAPI(
    title="AI Vehicle Damage Assessment Service",
    description=(
        "Localizes vehicle damage regions (dents, scratches, cracks, shattered glass, "
        "broken lamps, flat tires) from claim photos and provides provisional severity estimates. "
        "Advisory system only — does not make automated claim decisions."
    ),
    version="1.0.0",
    lifespan=lifespan,
)


@app.get(
    "/health",
    response_model=HealthResponse,
    summary="Service health and model readiness check",
)
async def health_check():
    """
    Returns service health, model load status, and active hardware device.
    Reports modelReady=True if either a local checkpoint or Roboflow is available.
    """
    from app.services.damage_detector import _get_roboflow_provider
    roboflow = _get_roboflow_provider()

    if damage_model.is_loaded:
        model_ready = True
        provider_name = settings.model_provider
        model_name = settings.model_name
        device_name = damage_model.device_name
    elif roboflow.is_configured:
        model_ready = True
        provider_name = roboflow.provider_name
        model_name = roboflow.model_name
        device_name = "cloud (roboflow)"
    else:
        model_ready = False
        provider_name = settings.model_provider
        model_name = settings.model_name
        device_name = damage_model.device_name

    return HealthResponse(
        status="UP",
        modelReady=model_ready,
        modelName=model_name,
        modelVersion=settings.model_version,
        provider=provider_name,
        device=device_name,
    )


@app.post(
    "/api/v1/assess-damage",
    response_model=AssessmentResponse,
    responses={
        400: {"model": ErrorResponse, "description": "Invalid image or parameters"},
        413: {"model": ErrorResponse, "description": "Image exceeds size limit"},
    },
    summary="Assess vehicle damage from photograph",
)
async def assess_vehicle_damage(
    file: UploadFile = File(
        ...,
        description="Vehicle damage photo (JPEG or PNG, max 10 MB)"
    ),
):
    """
    Process an uploaded vehicle damage image:
    1. Validates image MIME type and file integrity.
    2. Enforces maximum file size limit (10 MB).
    3. Executes Faster R-CNN object detection to localize damage.
    4. Computes provisional heuristic severity.
    5. Returns structured JSON containing detections, bounding boxes, and warnings.
    """
    # Check 1: Empty file check via upload metadata
    if file.size is not None and file.size == 0:
        raise HTTPException(
            status_code=400,
            detail="Uploaded image file is empty.",
        )

    # Check 2: Content type validation
    content_type = file.content_type or ""
    if content_type not in ALLOWED_CONTENT_TYPES:
        raise HTTPException(
            status_code=400,
            detail=(
                f"Unsupported content type '{content_type}'. "
                f"Only JPEG (image/jpeg) and PNG (image/png) are accepted."
            ),
        )

    # Check 3: Read bytes and enforce size limit
    image_bytes = await file.read()

    if len(image_bytes) == 0:
        raise HTTPException(
            status_code=400,
            detail="Uploaded image file is empty.",
        )

    if len(image_bytes) > MAX_FILE_SIZE:
        raise HTTPException(
            status_code=413,
            detail=(
                f"File size ({len(image_bytes) / (1024 * 1024):.2f} MB) exceeds maximum "
                f"permitted limit of {settings.max_image_size_mb} MB."
            ),
        )

    # Execute damage assessment pipeline
    logger.info(
        "Processing damage assessment request: filename=%s, size=%d bytes",
        file.filename or "unknown",
        len(image_bytes),
    )
    result = assess_damage(image_bytes)

    return JSONResponse(
        content=result.model_dump(by_alias=True),
        status_code=200,
    )


if __name__ == "__main__":
    import uvicorn
    uvicorn.run(
        "app.main:app",
        host=settings.ai_service_host,
        port=settings.ai_service_port,
        reload=True,
    )
