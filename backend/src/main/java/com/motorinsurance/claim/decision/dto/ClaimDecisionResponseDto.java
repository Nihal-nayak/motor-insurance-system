package com.motorinsurance.claim.decision.dto;

import com.motorinsurance.claim.decision.enums.DecisionType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Response DTO containing claim decision details.
 *
 * Used when returning decision information through REST APIs.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClaimDecisionResponseDto {

    // Unique identifier of the decision.
    private Long id;

    // Claim to which this decision belongs.
    private Long claimId;

    // Final decision outcome.
    private DecisionType decision;

    // Explanation supporting the decision.
    private String reason;

    // User who recorded the decision.
    private Long decidedBy;

    // Timestamp when the decision was recorded.
    private LocalDateTime decidedAt;
}
