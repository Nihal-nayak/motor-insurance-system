
package com.motorinsurance.claim.activity.service;

import com.motorinsurance.claim.activity.dto.ClaimActivityResponseDto;
import com.motorinsurance.claim.activity.dto.UpdateActivityStatusRequestDto;
import com.motorinsurance.claim.activity.entity.ClaimActivity;
import com.motorinsurance.claim.activity.enums.ActivityStatus;
import com.motorinsurance.claim.activity.mapper.ClaimActivityMapper;
import com.motorinsurance.claim.activity.repository.ClaimActivityRepository;

import com.motorinsurance.claim.exception.ClaimNotFoundException;
import com.motorinsurance.claim.repository.ClaimRepository;

import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.service.UserService;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Service responsible for managing activities associated with claims.
 *
 * Handles activity creation and retrieval while keeping
 * business logic separate from the REST controller.
 */
@Service
@RequiredArgsConstructor
public class ClaimActivityService {

    // Repository used to create and retrieve claim activities.
    private final ClaimActivityRepository claimActivityRepository;

    // Repository used to verify that a claim exists.
    private final ClaimRepository claimRepository;

    // Service used to validate the assigned adjuster.
    private final UserService userService;

    // Mapper converts activity entities into response DTOs.
    private final ClaimActivityMapper claimActivityMapper;


    /**
     * Creates a new activity for an existing insurance claim.
     *
     * @param claimNumber unique claim identifier
     * @param assignedUserId ID of the assigned adjuster
     * @param activityType type of activity
     * @param description additional activity details
     * @param dueAt deadline for completing the activity
     * @return created activity response
     */
    @Transactional
    public ClaimActivityResponseDto createActivity(
            String claimNumber,
            Long assignedUserId,
            String activityType,
            String description,
            LocalDateTime dueAt) {

        // Step 1: Find the claim using its unique claim number.
        var claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() ->
                        new ClaimNotFoundException(claimNumber));

        // Step 2: Verify that the assigned user is an active adjuster.
        User adjuster = userService.getActiveAdjuster(assignedUserId);

        // Step 3: Build the activity with its initial PENDING status.
        ClaimActivity activity = ClaimActivity.builder()
                .claimId(claim.getId())
                .assignedUserId(adjuster.getId())
                .activityType(activityType)
                .description(description)
                .status(ActivityStatus.PENDING)
                .dueAt(dueAt)
                .build();

        // Step 4: Save the activity in the database.
        ClaimActivity savedActivity =
                claimActivityRepository.save(activity);

        // Step 5: Convert the saved entity into a response DTO.
        return claimActivityMapper.toResponseDto(savedActivity);
    }


    /**
     * Retrieves all activities associated with a claim.
     *
     * @param claimNumber unique claim identifier
     * @return list of activity response DTOs
     */
    @Transactional(readOnly = true)
    public List<ClaimActivityResponseDto> getActivitiesByClaimNumber(
            String claimNumber) {

        // Step 1: Find the claim using its unique claim number.
        var claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() ->
                        new ClaimNotFoundException(claimNumber));

        // Step 2: Retrieve all activities linked to the claim.
        List<ClaimActivity> activities =
                claimActivityRepository.findByClaimId(claim.getId());

        // Step 3: Convert every activity entity into a response DTO.
        return activities.stream()
                .map(claimActivityMapper::toResponseDto)
                .toList();
    }

    /**
     * Updates the status of an existing claim activity.
     *
     * Allowed transitions:
     * PENDING -> IN_PROGRESS or CANCELLED
     * IN_PROGRESS -> COMPLETED or CANCELLED
     *
     * @param activityId unique activity identifier
     * @param newStatus requested new status
     * @return updated activity response
     */
    @Transactional
    public ClaimActivityResponseDto updateActivityStatus(
            Long activityId,
            ActivityStatus newStatus) {

        // Step 1: Find the activity or report that it does not exist.
        ClaimActivity activity = claimActivityRepository.findById(activityId)
                .orElseThrow(() ->
                        new ResponseStatusException(
                                HttpStatus.NOT_FOUND,
                                "Activity not found with ID: " + activityId));

        // Step 2: Read the activity's current status.
        ActivityStatus currentStatus = activity.getStatus();

        // Step 3: Check whether the requested transition is allowed.
        boolean isValidTransition =
                (currentStatus == ActivityStatus.PENDING
                        && (newStatus == ActivityStatus.IN_PROGRESS
                        || newStatus == ActivityStatus.CANCELLED))
                        ||
                        (currentStatus == ActivityStatus.IN_PROGRESS
                                && (newStatus == ActivityStatus.COMPLETED
                                || newStatus == ActivityStatus.CANCELLED));

        // Prevent invalid transitions, including changing a completed
        // or cancelled activity to another status.
        if (!isValidTransition) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid activity status transition: "
                            + currentStatus + " -> " + newStatus);
        }

        // Step 4: Update the activity status.
        activity.setStatus(newStatus);

        // Step 5: Record the completion timestamp when work is completed.
        if (newStatus == ActivityStatus.COMPLETED) {
            activity.setCompletedAt(java.time.LocalDateTime.now());
        }

        // Step 6: Save the updated activity.
        ClaimActivity updatedActivity =
                claimActivityRepository.save(activity);

        // Step 7: Return the updated activity as a response DTO.
        return claimActivityMapper.toResponseDto(updatedActivity);
    }

}
