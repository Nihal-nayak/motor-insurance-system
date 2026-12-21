package com.motorinsurance.auth.exception;

/**
 * Thrown when a registration request uses an email address
 * that already exists in the users table.
 */
public class DuplicateEmailException extends RuntimeException {

    public DuplicateEmailException(String message) {
        super(message);
    }
}
