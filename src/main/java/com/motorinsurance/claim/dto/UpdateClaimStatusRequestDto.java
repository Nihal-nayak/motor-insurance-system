
package com.motorinsurance.claim.dto;

import com.motorinsurance.claim.enums.ClaimStatus;

import jakarta.validation.constraints.NotNull;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO used to update the lifecycle status of a claim.

 * The client sends the desired status through the API.
 * ClaimWorkflowService checks whether the transition is allowed.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateClaimStatusRequestDto {

    // The new status requested for the claim.
    // Example: UNDER_REVIEW, INVESTIGATION, APPROVED.
    @NotNull(message = "Claim status is required")
    private ClaimStatus status;
}

