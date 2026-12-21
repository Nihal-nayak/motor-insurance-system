package com.motorinsurance.claim.settlement.enums;

/**
 * Payment state stored in settlements.payment_status.
 */
public enum PaymentStatus {

    // Settlement has been calculated and is waiting for payout.
    PENDING,

    // Simulated payout succeeded.
    PAID,

    // Simulated payout was declined. The claim stays unsettled.
    FAILED
}
