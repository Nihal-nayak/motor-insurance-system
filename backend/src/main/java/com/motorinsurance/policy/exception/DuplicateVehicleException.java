package com.motorinsurance.policy.exception;

/**
 * Thrown when an attempt is made to register a vehicle whose registration number
 * already exists in the system.
 */
public class DuplicateVehicleException extends RuntimeException {

    public DuplicateVehicleException(String message) {
        super(message);
    }
}
