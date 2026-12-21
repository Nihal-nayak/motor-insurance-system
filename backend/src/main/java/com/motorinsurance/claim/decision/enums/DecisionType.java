package com.motorinsurance.claim.decision.enums;

/**
 * Defines the possible outcomes of a claim decision.
 *
 * These values are stored as readable strings in the
 * claim_decisions.decision column.
 */
public enum DecisionType {

    // Claim has been approved for further settlement processing.
    APPROVED,

    // Claim has been rejected and will not proceed to settlement.
    REJECTED
}
