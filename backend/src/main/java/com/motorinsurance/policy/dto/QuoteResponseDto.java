package com.motorinsurance.policy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Response payload representing a calculated insurance quote.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuoteResponseDto {

    private String quoteId;
    private Long customerId;
    private Long vehicleId;

    // Vehicle details
    private String vehicleRegistrationNumber;
    private String vehicleMake;
    private String vehicleModel;
    private Integer vehicleYear;

    // Coverage & Pricing breakdown
    private String coverageType;
    private BigDecimal insuredDeclaredValue;
    private BigDecimal basePremium;
    private BigDecimal coverageRatePercent;
    private BigDecimal loadingAmount;
    private BigDecimal discountAmount;
    private BigDecimal netPremium;
    private BigDecimal gstRatePercent;
    private BigDecimal gstAmount;
    private BigDecimal finalPremium;

    // Coverage terms
    private BigDecimal coverageLimit;
    private BigDecimal deductibleAmount;
    private String currencyCode;

    private LocalDateTime createdAt;
    private LocalDateTime expiresAt;
}
