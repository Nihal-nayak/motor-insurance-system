package com.motorinsurance.claim.decision.controller;

import com.motorinsurance.claim.decision.dto.ClaimDecisionResponseDto;
import com.motorinsurance.claim.decision.dto.CreateClaimDecisionRequestDto;
import com.motorinsurance.claim.decision.service.ClaimDecisionService;
import com.motorinsurance.claim.security.ClaimAuthorizationService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller responsible for claim decision operations.
 *
 * Supports:
 * 1. Recording a final approve/reject decision for a claim.
 * 2. Retrieving the decision history for a claim.
 */
@RestController
@RequestMapping("/api/claims/{claimNumber}/decisions")
@RequiredArgsConstructor
public class ClaimDecisionController {

    // Service responsible for claim decision business logic.
    private final ClaimDecisionService claimDecisionService;

    // Service responsible for claim resource authorization.
    private final ClaimAuthorizationService claimAuthorizationService;

    /**
     * Records a final decision for an existing claim.
     *
     * @param claimNumber unique claim identifier
     * @param request decision details submitted by the adjuster
     * @return newly created decision
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADJUSTER', 'ADMIN')")
    public ResponseEntity<ClaimDecisionResponseDto> createDecision(
            @PathVariable String claimNumber,
            @Valid @RequestBody CreateClaimDecisionRequestDto request) {

        claimAuthorizationService.verifyCanManageClaim(claimNumber);

        ClaimDecisionResponseDto response =
                claimDecisionService.createDecision(claimNumber, request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Retrieves the decision history for a claim.
     *
     * @param claimNumber unique claim identifier
     * @return list of decisions belonging to the claim
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('POLICYHOLDER', 'ADJUSTER', 'ADMIN')")
    public ResponseEntity<List<ClaimDecisionResponseDto>> getDecisionHistory(
            @PathVariable String claimNumber) {

        claimAuthorizationService.verifyCanAccessClaim(claimNumber);

        List<ClaimDecisionResponseDto> decisions =
                claimDecisionService.getDecisionHistory(claimNumber);

        return ResponseEntity.ok(decisions);
    }
}
