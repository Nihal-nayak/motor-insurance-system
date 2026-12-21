package com.motorinsurance.claim.assessment.dto;

import com.motorinsurance.claim.assessment.enums.AssessmentStatus;
import com.motorinsurance.claim.assessment.enums.DamageSeverity;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Response DTO containing damage assessment details.
 *
 * Used when returning assessment information through REST APIs.
 * The findingsJson field is included so the adjuster can
 * review the full AI findings.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class DamageAssessmentResponseDto {

    // Unique identifier of the assessment.
    private Long id;

    // Claim to which this assessment belongs.
    private Long claimId;

    // Evidence file that was assessed.
    private Long evidenceId;

    // AI service provider name.
    private String provider;

    // Model used for the assessment.
    private String modelName;

    // Overall damage severity classification.
    private DamageSeverity severity;

    // Full AI findings as a JSON string.
    private String findingsJson;

    // Overall confidence score (0.0 to 1.0).
    private Double confidence;

    // Indicates whether confidence represents genuine model inference
    // (true for COMPLETED, false for MODEL_NOT_CONFIGURED / unexecuted).
    private Boolean confidenceAvailable;

    // Status of the assessment process.
    private AssessmentStatus assessmentStatus;

    // Timestamp when the assessment was created.
    private LocalDateTime createdAt;
}
