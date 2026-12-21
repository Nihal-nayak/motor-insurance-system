package com.motorinsurance.policy.exception;

/**
 * Thrown when attempting to purchase a policy for a vehicle that already has an active policy.
 */
public class DuplicatePolicyException extends RuntimeException {

    public DuplicatePolicyException(String message) {
        super(message);
    }
}
