
package com.motorinsurance.user.exception;

/**
 * Custom exception for user-related validation failures.
 *
 * Handles scenarios such as:
 * 1. User does not exist.
 * 2. User account is inactive.
 * 3. User does not have the required role.
 */
public class UserValidationException extends RuntimeException {

    /**
     * Creates an exception with a specific validation message.
     *
     * @param message explains why user validation failed
     */
    public UserValidationException(String message) {
        super(message);
    }
}

