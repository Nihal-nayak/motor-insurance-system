package com.motorinsurance.claim.assessment.controller;

import com.motorinsurance.claim.assessment.dto.DamageAssessmentResponseDto;
import com.motorinsurance.claim.assessment.service.DamageAssessmentService;
import com.motorinsurance.claim.security.ClaimAuthorizationService;
import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.security.SecurityUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST controller for AI damage assessment operations.
 *
 * Supports:
 * 1. Triggering an AI assessment for a claim's evidence file.
 * 2. Retrieving all assessments for a claim.
 * 3. Retrieving one specific assessment.
 *
 * The AI assessment is advisory only and does not modify
 * claim status or automatically make claim decisions.
 */
@RestController
@RequestMapping("/api/claims/{claimNumber}")
@RequiredArgsConstructor
public class DamageAssessmentController {

    // Service responsible for damage assessment business logic.
    private final DamageAssessmentService damageAssessmentService;

    // Service responsible for resource-level claim authorization.
    private final ClaimAuthorizationService claimAuthorizationService;

    /**
     * Triggers an AI damage assessment for a specific evidence file.
     *
     * The evidence image is sent to the Python AI service for analysis.
     * The assessment result is persisted and returned.
     *
     * Security:
     * - Requires authentication and ADJUSTER or ADMIN role.
     * - Caller must be actively assigned to the claim (or admin).
     * - The requesting user is securely derived from the SecurityContext,
     *   never trusted from query parameters or request bodies.
     *
     * @param claimNumber unique claim identifier
     * @param evidenceId evidence file to assess
     * @return newly created damage assessment
     */
    @PostMapping("/evidence/{evidenceId}/assessments")
    @PreAuthorize("hasRole('ADJUSTER') or hasRole('ADMIN')")
    public ResponseEntity<DamageAssessmentResponseDto> triggerAssessment(
            @PathVariable String claimNumber,
            @PathVariable Long evidenceId) {

        // Enforce adjuster assignment check: unassigned or other adjusters cannot trigger assessment
        claimAuthorizationService.verifyCanManageClaim(claimNumber);

        Long currentUserId = SecurityUtils.getCurrentUser()
                .map(SecurityUser::getId)
                .orElse(null);

        return triggerAssessment(claimNumber, evidenceId, currentUserId);
    }

    /**
     * Programmatic overload for triggering assessment with explicit user ID.
     */
    public ResponseEntity<DamageAssessmentResponseDto> triggerAssessment(
            String claimNumber,
            Long evidenceId,
            Long requestedBy) {

        DamageAssessmentResponseDto response =
                damageAssessmentService.triggerAssessment(
                        claimNumber, evidenceId, requestedBy
                );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Retrieves all damage assessments for a claim.
     *
     * @param claimNumber unique claim identifier
     * @return assessments belonging to the claim, newest first
     */
    @GetMapping("/assessments")
    @PreAuthorize("hasAnyRole('ADJUSTER', 'ADMIN', 'POLICYHOLDER')")
    public ResponseEntity<List<DamageAssessmentResponseDto>> getAssessmentsByClaim(
            @PathVariable String claimNumber) {

        claimAuthorizationService.verifyCanAccessClaim(claimNumber);

        List<DamageAssessmentResponseDto> assessments =
                damageAssessmentService.getAssessmentsByClaim(claimNumber);

        return ResponseEntity.ok(assessments);
    }

    /**
     * Retrieves one specific damage assessment.
     *
     * @param claimNumber unique claim identifier
     * @param assessmentId assessment identifier
     * @return assessment details
     */
    @GetMapping("/assessments/{assessmentId}")
    @PreAuthorize("hasAnyRole('ADJUSTER', 'ADMIN', 'POLICYHOLDER')")
    public ResponseEntity<DamageAssessmentResponseDto> getAssessment(
            @PathVariable String claimNumber,
            @PathVariable Long assessmentId) {

        claimAuthorizationService.verifyCanAccessClaim(claimNumber);

        DamageAssessmentResponseDto assessment =
                damageAssessmentService.getAssessment(
                        claimNumber, assessmentId
                );

        return ResponseEntity.ok(assessment);
    }
}
