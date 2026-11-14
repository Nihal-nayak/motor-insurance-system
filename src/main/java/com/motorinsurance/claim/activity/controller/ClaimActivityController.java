
package com.motorinsurance.claim.activity.controller;

import com.motorinsurance.claim.activity.dto.ClaimActivityResponseDto;
import com.motorinsurance.claim.activity.dto.CreateClaimActivityRequestDto;
import com.motorinsurance.claim.activity.dto.UpdateActivityStatusRequestDto;
import com.motorinsurance.claim.activity.service.ClaimActivityService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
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


    /**
     * Creates a new activity for an existing claim.
     *
     * @param claimNumber unique claim identifier
     * @param request activity creation details
     * @return newly created activity
     */
    @PostMapping
    public ResponseEntity<ClaimActivityResponseDto> createActivity(
            @PathVariable String claimNumber,
            @Valid @RequestBody CreateClaimActivityRequestDto request) {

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
    public ResponseEntity<List<ClaimActivityResponseDto>> getActivities(
            @PathVariable String claimNumber) {

        // Retrieve activities using the claim number.
        List<ClaimActivityResponseDto> activities =
                claimActivityService.getActivitiesByClaimNumber(claimNumber);

        // Return HTTP 200 OK with the activity list.
        return ResponseEntity.ok(activities);
    }


    /**
     * Updates the status of an existing claim activity.
     *
     * @param activityId unique activity identifier
     * @param request contains the new activity status
     * @return updated activity details
     */
    @PatchMapping("/{activityId}/status")
    public ResponseEntity<ClaimActivityResponseDto> updateActivityStatus(
            @PathVariable Long activityId,
            @Valid @RequestBody UpdateActivityStatusRequestDto request) {

        // Update the activity status through the service layer.
        ClaimActivityResponseDto response =
                claimActivityService.updateActivityStatus(
                        activityId,
                        request.getStatus()
                );

        // Return HTTP 200 OK with the updated activity.
        return ResponseEntity.ok(response);
    }

}

