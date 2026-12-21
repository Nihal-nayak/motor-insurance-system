package com.motorinsurance.policy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request payload for purchasing an insurance policy through simulated payment.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PolicyPurchaseRequestDto {

    @NotNull(message = "Vehicle ID is required")
    @Positive(message = "Vehicle ID must be positive")
    private Long vehicleId;

    @NotBlank(message = "Coverage type is required")
    private String coverageType;

    /**
     * Optional custom Insured Declared Value (IDV).
     */
    private BigDecimal insuredDeclaredValue;

    /**
     * Simulated payment method (e.g. SIMULATED_NET_BANKING, SIMULATED_UPI).
     */
    @Builder.Default
    private String paymentMethod = "SIMULATED_NET_BANKING";

    /**
     * Flag to simulate payment failure for demonstration and test scenarios.
     */
    @Builder.Default
    private Boolean simulatePaymentFailure = false;

    /**
     * Optional client-supplied premium figure.
     * The backend strictly IGNORES this value and recalculates the real premium.
     */
    private BigDecimal clientSuppliedPremium;
}
