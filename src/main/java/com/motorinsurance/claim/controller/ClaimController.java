
package com.motorinsurance.claim.controller;

import com.motorinsurance.claim.dto.AssignAdjusterRequestDto;
import com.motorinsurance.claim.dto.ClaimRegistrationResponseDto;
import com.motorinsurance.claim.dto.ClaimResponseDto;
import com.motorinsurance.claim.dto.CreateClaimRequestDto;
import com.motorinsurance.claim.dto.UpdateClaimStatusRequestDto;

import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.mapper.ClaimMapper;
import com.motorinsurance.claim.service.ClaimService;
import com.motorinsurance.claim.service.ClaimWorkflowService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

/**
 * REST controller responsible for claim-related API operations.
 *
 * Supports:
 * 1. Retrieving an existing claim.
 * 2. Registering a new claim (FNOL).
 * 3. Updating the lifecycle status of a claim.
 * 4. Assigning an insurance adjuster to a claim.
 */
@RestController
@RequestMapping("/api/claims")
@RequiredArgsConstructor
public class ClaimController {

    // Service responsible for claim registration and retrieval.
    private final ClaimService claimService;

    // Service responsible for claim lifecycle and adjuster assignment.
    private final ClaimWorkflowService claimWorkflowService;

    // Mapper converts Claim entities into response DTOs.
    private final ClaimMapper claimMapper;

    /**
     * Retrieves an existing claim using its unique claim number.
     *
     * @param claimNumber unique claim identifier
     * @return claim details
     */
    @GetMapping("/{claimNumber}")
    public ResponseEntity<ClaimResponseDto> getClaimByNumber(
            @PathVariable String claimNumber) {

        return ResponseEntity.ok(
                claimService.getClaimByNumber(claimNumber)
        );
    }

    /**
     * Registers a new First Notice of Loss (FNOL).
     *
     * @param request claim registration details
     * @return registered claim with policy validation result
     */
    @PostMapping
    public ResponseEntity<ClaimRegistrationResponseDto> registerClaim(
            @Valid @RequestBody CreateClaimRequestDto request) {

        ClaimRegistrationResponseDto response =
                claimService.registerClaim(request);

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Updates the lifecycle status of an existing claim.
     *
     * @param claimNumber unique claim identifier
     * @param request contains the requested new claim status
     * @return updated claim details
     */
    @PatchMapping("/{claimNumber}/status")
    public ResponseEntity<ClaimResponseDto> updateClaimStatus(
            @PathVariable String claimNumber,
            @Valid @RequestBody UpdateClaimStatusRequestDto request) {

        // Step 1: Validate and update the claim status.
        Claim updatedClaim = claimWorkflowService.updateClaimStatus(
                claimNumber,
                request.getStatus()
        );

        // Step 2: Convert the updated entity into a response DTO.
        ClaimResponseDto response =
                claimMapper.toResponseDto(updatedClaim);

        // Step 3: Return the updated claim.
        return ResponseEntity.ok(response);
    }

    /**
     * Assigns an eligible insurance adjuster to an existing claim.
     *
     * @param claimNumber unique claim identifier
     * @param request contains the adjuster's user ID
     * @return updated claim details
     */
    @PatchMapping("/{claimNumber}/adjuster")
    public ResponseEntity<ClaimResponseDto> assignAdjuster(
            @PathVariable String claimNumber,
            @Valid @RequestBody AssignAdjusterRequestDto request) {

        // Step 1: Validate the adjuster and assign them to the claim.
        Claim updatedClaim = claimWorkflowService.assignAdjuster(
                claimNumber,
                request.getAdjusterId()
        );

        // Step 2: Convert the updated claim into a response DTO.
        ClaimResponseDto response =
                claimMapper.toResponseDto(updatedClaim);

        // Step 3: Return the updated claim.
        return ResponseEntity.ok(response);
    }
}
