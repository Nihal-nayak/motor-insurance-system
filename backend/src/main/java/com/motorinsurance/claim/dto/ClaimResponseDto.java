
package com.motorinsurance.claim.dto;

import com.motorinsurance.claim.enums.ClaimStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClaimResponseDto {

    private Long id;
    private String claimNumber;
    private Long policyId;
    private LocalDateTime incidentDate;
    private String incidentLocation;
    private String incidentDescription;
    private BigDecimal reportedLoss;
    private ClaimStatus status;

    // Null until an administrator assigns an adjuster.
    private Long assignedAdjusterId;
}
