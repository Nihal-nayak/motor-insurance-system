
package com.motorinsurance.policy.dto;

import com.motorinsurance.policy.enums.PolicyValidationStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Represents the result of preliminary insurance policy validation.
 *
 * Includes policy details, coverage information, estimated financial
 * values and reasons supporting the validation outcome.
 *
 * This response does not represent final claim approval.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PolicyValidationResponseDto {

    private String policyNumber;

    private LocalDate accidentDate;

    private String coverageType;

    /**
     * Possible outcomes:
     * ELIGIBLE_FOR_REVIEW, NOT_ELIGIBLE, MANUAL_REVIEW_REQUIRED.
     */
    // Represents the typed outcome of preliminary policy validation.
    private PolicyValidationStatus validationStatus;

    private String policyStatus;

    private BigDecimal coverageLimit;

    private BigDecimal deductibleAmount;

    private BigDecimal reportedLoss;

    /** Preliminary amount after applying coverage limit and deductible. */
    private BigDecimal estimatedPayableAmount;

    /** Explains the checks performed and any conditions identified. */
    private List<String> validationMessages;
}
