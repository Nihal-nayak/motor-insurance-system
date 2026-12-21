
package com.motorinsurance.claim.activity.controller;

import com.motorinsurance.claim.activity.dto.ClaimActivityResponseDto;
import com.motorinsurance.claim.activity.dto.CreateClaimActivityRequestDto;
import com.motorinsurance.claim.activity.dto.UpdateActivityStatusRequestDto;
import com.motorinsurance.claim.activity.service.ClaimActivityService;
import com.motorinsurance.claim.security.ClaimAuthorizationService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * REST controller responsible for claim activity operations.
 *
 * Supports:
 * 1. Creating activities for an insurance claim.
 * 2. Retrieving all activities associated with a claim.
 */
@RestController
@RequestMapping("/api/claims/{claimNumber}/activities")
@RequiredArgsConstructor
public class ClaimActivityController {

    // Service responsible for claim activity business logic.
    private final ClaimActivityService claimActivityService;

    // Service responsible for claim resource authorization.
    private final ClaimAuthorizationService claimAuthorizationService;


    /**
     * Creates a new activity for an existing claim.
     *
     * @param claimNumber unique claim identifier
     * @param request activity creation details
     * @return newly created activity
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADJUSTER', 'ADMIN')")
    public ResponseEntity<ClaimActivityResponseDto> createActivity(
            @PathVariable String claimNumber,
            @Valid @RequestBody CreateClaimActivityRequestDto request) {

        claimAuthorizationService.verifyCanManageClaim(claimNumber);

        // Step 1: Create the activity with its assigned adjuster,
        // description, activity type, and optional due date.
        ClaimActivityResponseDto response =
                claimActivityService.createActivity(
                        claimNumber,
                        request.getAssignedUserId(),
                        request.getActivityType(),
                        request.getDescription(),
                        request.getDueAt()
                );

        // Step 2: Return HTTP 201 Created with activity details.
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }


    /**
     * Retrieves all activities associated with a claim.
     *
     * @param claimNumber unique claim identifier
     * @return list of activities belonging to the claim
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('POLICYHOLDER', 'ADJUSTER', 'ADMIN')")
    public ResponseEntity<List<ClaimActivityResponseDto>> getActivities(
            @PathVariable String claimNumber) {

        claimAuthorizationService.verifyCanAccessClaim(claimNumber);

        // Retrieve activities using the claim number.
        List<ClaimActivityResponseDto> activities =
                claimActivityService.getActivitiesByClaimNumber(claimNumber);

        // Return HTTP 200 OK with the activity list.
        return ResponseEntity.ok(activities);
    }


    /**
     * Updates the status of an existing claim activity.
     *
     * @param claimNumber unique claim identifier
     * @param activityId unique activity identifier
     * @param request contains the new activity status
     * @return updated activity details
     */
    @PatchMapping("/{activityId}/status")
    @PreAuthorize("hasAnyRole('ADJUSTER', 'ADMIN')")
    public ResponseEntity<ClaimActivityResponseDto> updateActivityStatus(
            @PathVariable String claimNumber,
            @PathVariable Long activityId,
            @Valid @RequestBody UpdateActivityStatusRequestDto request) {

        claimAuthorizationService.verifyCanManageClaim(claimNumber);

        // Update the activity status through the service layer.
        ClaimActivityResponseDto response =
                claimActivityService.updateActivityStatus(
                        activityId,
                        request.getStatus()
                );

        // Return HTTP 200 OK with the updated activity.
        return ResponseEntity.ok(response);
    }

    /**
     * Programmatic overload without claimNumber path variable.
     */
    public ResponseEntity<ClaimActivityResponseDto> updateActivityStatus(
            Long activityId,
            UpdateActivityStatusRequestDto request) {

        ClaimActivityResponseDto response =
                claimActivityService.updateActivityStatus(
                        activityId,
                        request.getStatus()
                );

        return ResponseEntity.ok(response);
    }

}

