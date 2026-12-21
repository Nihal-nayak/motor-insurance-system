package com.motorinsurance.policy.exception;

/**
 * Thrown when an unsupported, blank, or invalid insurance coverage is requested.
 */
public class InvalidCoverageException extends RuntimeException {

    public InvalidCoverageException(String message) {
        super(message);
    }
}
