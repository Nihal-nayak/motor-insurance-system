
package com.motorinsurance.claim.activity.dto;

import com.motorinsurance.claim.activity.enums.ActivityStatus;

import jakarta.validation.constraints.NotNull;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO used to update the status of a claim activity.
 *
 * Example:
 * PENDING -> IN_PROGRESS -> COMPLETED
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class UpdateActivityStatusRequestDto {

    // New status requested for the activity.
    // Must be one of the values defined in ActivityStatus.
    @NotNull(message = "Activity status is required")
    private ActivityStatus status;
}
