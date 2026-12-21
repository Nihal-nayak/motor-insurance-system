
package com.motorinsurance.claim.activity.dto;

import com.motorinsurance.claim.activity.enums.ActivityStatus;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Response DTO containing claim activity details.
 *
 * Used when returning activity information through REST APIs.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClaimActivityResponseDto {

    // Unique identifier of the activity.
    private Long id;

    // Claim to which this activity belongs.
    private Long claimId;

    // User responsible for completing the activity.
    private Long assignedUserId;

    // Type of activity.
    private String activityType;

    // Description of the activity.
    private String description;

    // Current activity status.
    private ActivityStatus status;

    // Activity deadline.
    private LocalDateTime dueAt;

    // Activity creation timestamp.
    private LocalDateTime createdAt;

    // Timestamp when the activity was completed.
    private LocalDateTime completedAt;
}
