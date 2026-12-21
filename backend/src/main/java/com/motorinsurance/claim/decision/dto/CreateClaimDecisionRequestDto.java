package com.motorinsurance.claim.decision.dto;

import com.motorinsurance.claim.decision.enums.DecisionType;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO used to record a final decision for an insurance claim.
 *
 * Contains the deciding adjuster, the decision outcome,
 * and the supporting reason.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateClaimDecisionRequestDto {

    // ID of the adjuster who is recording the decision.
    @NotNull(message = "Decided-by user ID is required")
    @Positive(message = "Decided-by user ID must be positive")
    private Long decidedBy;

    // Decision outcome, such as APPROVED or REJECTED.
    @NotNull(message = "Decision is required")
    private DecisionType decision;

    // Explanation supporting the approval or rejection.
    @NotBlank(message = "Decision reason is required")
    private String reason;
}
