package com.motorinsurance.claim.settlement.dto;

import jakarta.validation.constraints.NotNull;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Controls a simulated payout. The client cannot supply an amount.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SimulatePayoutRequestDto {

    // When true, the payout is declined and the claim is not settled.
    @NotNull(message = "simulateFailure is required")
    private Boolean simulateFailure;
}
