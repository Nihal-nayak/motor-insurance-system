package com.motorinsurance.policy.exception;

/**
 * Thrown when simulated payment authorization fails.
 */
public class PaymentFailedException extends RuntimeException {

    public PaymentFailedException(String message) {
        super(message);
    }
}
