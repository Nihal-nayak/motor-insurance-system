package com.motorinsurance.policy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response payload returned after policy purchase and simulated payment.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PolicyPurchaseResponseDto {

    private String paymentStatus;
    private String transactionReference;
    private BigDecimal amountPaid;
    private String currencyCode;
    private LocalDateTime paymentTimestamp;
    private PolicyResponseDto policy;
    private String message;
}
