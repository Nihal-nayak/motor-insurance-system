"""
Application configuration loaded from environment variables.

Uses pydantic-settings to read values from a .env file or
the system environment. Defaults are safe for local development.
"""

from pathlib import Path
from dotenv import load_dotenv
from pydantic_settings import BaseSettings, SettingsConfigDict

# Automatically load .env from the ai-service directory into os.environ
_env_path = Path(__file__).resolve().parent.parent / ".env"
if _env_path.is_file():
    load_dotenv(dotenv_path=_env_path, override=False)


class Settings(BaseSettings):
    """Configuration settings for the AI vehicle damage assessment service."""

    # Server host and port
    ai_service_host: str = "0.0.0.0"
    ai_service_port: int = 8000

    # Path to the trained PyTorch Faster R-CNN model weights checkpoint (.pth).
    # If the file does not exist or is empty, the service falls back to Roboflow or MODEL_NOT_CONFIGURED.
    # Set to a real checkpoint path only when a genuine CarDD model has been trained.
    model_path: str = ""

    # Human-readable model identifier and version returned in API responses.
    model_name: str = "cardd-faster-rcnn-resnet50-fpn"
    model_version: str = "1.0.0"

    # Provider name identifying this AI service.
    model_provider: str = "motor-insurance-ai"

    # Minimum detection confidence threshold (0.0 - 1.0).
    # Predictions below this threshold are discarded.
    confidence_threshold: float = 0.50

    # Maximum upload size in megabytes.
    max_image_size_mb: int = 10

    # Compute device: 'auto' (detects CUDA GPU, falls back to CPU), 'cuda', or 'cpu'.
    device: str = "auto"

    # Logging level (DEBUG, INFO, WARNING, ERROR).
    log_level: str = "INFO"

    # --- External Roboflow Provider (Hosted Workflow & Cloud Inference) ---
    roboflow_api_key: str = ""
    roboflow_workspace: str = "nihalps-workspace"
    roboflow_workflow_id: str = "general-segmentation-api-2"
    roboflow_api_url: str = "https://serverless.roboflow.com"
    roboflow_image_input_name: str = "image"
    roboflow_classes: str = "dent, scratch, crack, broken light, flat tire"
    roboflow_use_cache: bool = True
    roboflow_model_id: str = ""  # For legacy direct model endpoints (if workflow_id not used)
    roboflow_timeout: int = 30
    roboflow_confidence: float = 0.20

    model_config = SettingsConfigDict(
        env_file=str(_env_path) if _env_path.is_file() else ".env",
        env_file_encoding="utf-8",
        extra="ignore",
    )


# Single shared settings instance used across the application.
settings = Settings()