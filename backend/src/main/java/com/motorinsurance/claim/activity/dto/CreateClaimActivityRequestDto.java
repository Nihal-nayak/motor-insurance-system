
package com.motorinsurance.claim.activity.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Request DTO used to create a new activity for an insurance claim.
 *
 * Contains the assigned adjuster, activity type,
 * description, and optional deadline.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateClaimActivityRequestDto {

    // ID of the adjuster responsible for completing this activity.
    @NotNull(message = "Assigned user ID is required")
    @Positive(message = "Assigned user ID must be positive")
    private Long assignedUserId;

    // Type of activity, such as VEHICLE_INSPECTION.
    @NotBlank(message = "Activity type is required")
    private String activityType;

    // Additional information describing the task.
    private String description;

    // Optional deadline for completing the activity.
    private LocalDateTime dueAt;
}
