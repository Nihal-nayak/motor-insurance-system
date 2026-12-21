package com.motorinsurance.policy.exception;

/**
 * Thrown when a requested vehicle cannot be found or the vehicle ID is invalid.
 */
public class VehicleNotFoundException extends RuntimeException {

    public VehicleNotFoundException(String message) {
        super(message);
    }
}
