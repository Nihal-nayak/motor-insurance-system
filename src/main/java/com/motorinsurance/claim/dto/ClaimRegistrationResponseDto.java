package com.motorinsurance.claim.dto;

import com.motorinsurance.policy.dto.PolicyValidationResponseDto;
import lombok.*;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClaimRegistrationResponseDto {

    // Details of the newly registered insurance claim.
    private ClaimResponseDto claim;

    // Preliminary policy and coverage validation result.
    private PolicyValidationResponseDto policyValidation;
}