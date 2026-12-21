"""
Image validation, quality inspection, and preprocessing for damage assessment.

Validates uploaded images using Pillow and OpenCV, inspects photo quality,
and prepares tensors for Faster R-CNN object detection.
"""

import io
import logging
from typing import List, Optional, Tuple

try:
    import cv2
except ImportError:
    cv2 = None

import numpy as np
from PIL import Image, ImageFilter, ImageStat

logger = logging.getLogger(__name__)

# Supported image formats for AI inference.
SUPPORTED_FORMATS = {"JPEG", "PNG"}

# Standard ImageNet normalization parameters
IMAGENET_MEAN = np.array([0.485, 0.456, 0.406], dtype=np.float32)
IMAGENET_STD = np.array([0.229, 0.224, 0.225], dtype=np.float32)


def validate_image(image_bytes: bytes) -> Tuple[bool, str]:
    """
    Validate that the uploaded bytes represent a genuine, uncorrupted image.

    Checks:
    1. Image can be opened and parsed by Pillow.
    2. Format is JPEG or PNG.
    3. Image has valid dimensions (>= 50x50 pixels).
    4. Image can be decoded by OpenCV.

    Args:
        image_bytes: Raw bytes of the uploaded file.

    Returns:
        Tuple of (is_valid, error_message).
    """
    try:
        # Step 1: Open with Pillow and verify format
        image = Image.open(io.BytesIO(image_bytes))

        if image.format not in SUPPORTED_FORMATS:
            return False, (
                f"Unsupported image format: {image.format}. "
                f"Only JPEG and PNG images are accepted."
            )

        # Step 2: Force full pixel load to catch corrupt/truncated files
        image.load()

        # Step 3: Check minimum dimensions
        width, height = image.size
        if width < 50 or height < 50:
            return False, (
                f"Image too small ({width}x{height} pixels). "
                f"Minimum 50x50 pixels required for analysis."
            )

        # Step 4: Verify OpenCV can decode the image buffer (if cv2 is installed)
        if cv2 is not None:
            np_array = np.frombuffer(image_bytes, dtype=np.uint8)
            cv_image = cv2.imdecode(np_array, cv2.IMREAD_COLOR)
            if cv_image is None:
                return False, "Image data is corrupted or unreadable."

        logger.info("Image validated: format=%s, size=%dx%d", image.format, width, height)
        return True, ""

    except Exception as error:
        logger.warning("Image validation failed: %s", error)
        return False, f"Invalid image file: {str(error)}"


def decode_image_to_pil(image_bytes: bytes) -> Image.Image:
    """
    Decode raw bytes into a PIL RGB Image.

    Args:
        image_bytes: Validated image bytes.

    Returns:
        PIL RGB Image.
    """
    image = Image.open(io.BytesIO(image_bytes))
    return image.convert("RGB")


def prepare_tensor_for_detection(image: Image.Image):
    """
    Convert a PIL Image to a PyTorch tensor suitable for Faster R-CNN inference.
    Faster R-CNN expects a float32 tensor of shape [C, H, W] with values in [0.0, 1.0].

    Args:
        image: PIL RGB Image.

    Returns:
        torch.Tensor of shape [3, H, W].
    """
    try:
        import torch
        from torchvision.transforms import functional as F

        return F.to_tensor(image)
    except ImportError:
        # Fallback to NumPy array if torch is not installed
        arr = np.array(image, dtype=np.float32) / 255.0
        return np.transpose(arr, (2, 0, 1))


def get_image_quality_warnings(image_bytes: bytes) -> List[str]:
    """
    Analyze image quality and return advisory warnings for the adjuster.

    Evaluates:
    - Low resolution
    - Under-exposure (darkness)
    - Over-exposure (blown out highlights)
    - Low contrast
    - Motion blur or defocus

    Args:
        image_bytes: Validated raw image bytes.

    Returns:
        List of warning strings. Empty if image quality is good.
    """
    warnings: List[str] = []

    try:
        if cv2 is not None:
            np_array = np.frombuffer(image_bytes, dtype=np.uint8)
            bgr_image = cv2.imdecode(np_array, cv2.IMREAD_COLOR)
            if bgr_image is None:
                return ["Unable to analyse image quality."]
            gray = cv2.cvtColor(bgr_image, cv2.COLOR_BGR2GRAY)
            height, width = gray.shape
            mean_brightness = float(np.mean(gray))
            std_contrast = float(np.std(gray))
            laplacian_var = float(cv2.Laplacian(gray, cv2.CV_64F).var())
            has_laplacian = True
        else:
            pil_img = Image.open(io.BytesIO(image_bytes)).convert("L")
            width, height = pil_img.size
            stat = ImageStat.Stat(pil_img)
            mean_brightness = float(stat.mean[0])
            std_contrast = float(stat.stddev[0])
            has_laplacian = False

        # Check 1: Image resolution
        if width < 640 or height < 480:
            warnings.append(
                f"Low resolution photo ({width}x{height}). "
                f"Higher resolution photos improve damage detection accuracy."
            )

        # Check 2: Brightness
        if mean_brightness < 40:
            warnings.append(
                "Image appears very dark. "
                "Poor lighting may obscure hairline cracks or scratches."
            )
        elif mean_brightness > 220:
            warnings.append(
                "Image appears overexposed. "
                "Excessive glare or brightness may conceal surface damage."
            )

        # Check 3: Contrast
        if std_contrast < 20:
            warnings.append(
                "Image has very low contrast. "
                "Damage contours may be difficult to distinguish."
            )

        # Check 4: Blur detection
        if has_laplacian and laplacian_var < 50:
            warnings.append(
                "Image appears blurry. "
                "Sharper photos improve damage detection and localization."
            )

    except Exception as error:
        logger.warning("Image quality analysis failed: %s", error)
        warnings.append("Image quality could not be fully analysed.")

    return warnings
