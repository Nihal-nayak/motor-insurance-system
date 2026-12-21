package com.motorinsurance.claim.settlement.dto;

import com.motorinsurance.claim.settlement.enums.PaymentStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Settlement details returned by the API.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class SettlementResponseDto {

    private Long id;
    private Long claimId;
    private BigDecimal approvedAmount;
    private String currencyCode;
    private PaymentStatus paymentStatus;
    private String paymentReference;
    private LocalDateTime createdAt;
    private LocalDateTime paidAt;
}
