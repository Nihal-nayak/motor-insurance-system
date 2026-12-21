package com.motorinsurance.claim.enums;

/**
 * Defines the possible lifecycle statuses of an insurance claim.
 */
public enum ClaimStatus {

    FNOL_RECEIVED,
    UNDER_REVIEW,
    INVESTIGATION,
    APPROVED,
    REJECTED,
    SETTLEMENT_PENDING,
    SETTLED,
    CLOSED
}
