
package com.motorinsurance.claim.exception;

/**
 * Custom exception thrown when an invalid claim status transition
 * is requested.
 *
 * Example:
 * Attempting to move a claim directly from FNOL_RECEIVED to SETTLED.
 */
public class InvalidClaimStatusTransitionException extends RuntimeException {

    /**
     * Constructs an exception with the current and requested statuses.
     *
     * @param currentStatus current status of the claim
     * @param newStatus requested status
     */
    public InvalidClaimStatusTransitionException(
            String currentStatus,
            String newStatus) {

        super("Invalid claim status transition from "
                + currentStatus + " to " + newStatus);
    }
}
