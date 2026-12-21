package com.motorinsurance.claim.assessment.enums;

/**
 * Status of the AI damage assessment process.
 *
 * COMPLETED          - Model ran successfully and produced results.
 * MODEL_NOT_CONFIGURED - No trained model weights are installed.
 * PROCESSING_FAILED  - An error occurred during inference.
 * IMAGE_INVALID      - The uploaded image could not be processed.
 * SERVICE_UNAVAILABLE - The Python AI service could not be reached.
 */
public enum AssessmentStatus {

    COMPLETED,
    MODEL_NOT_CONFIGURED,
    PROCESSING_FAILED,
    IMAGE_INVALID,
    SERVICE_UNAVAILABLE
}
