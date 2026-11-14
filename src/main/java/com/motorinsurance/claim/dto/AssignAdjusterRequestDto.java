
package com.motorinsurance.claim.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * Request DTO used to assign an insurance adjuster to a claim.
 *
 * The client provides the ID of the user who should handle
 * the claim investigation.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AssignAdjusterRequestDto {

    // ID of the user who will be assigned as the adjuster.
    // Must be a positive, non-null value.
    @NotNull(message = "Adjuster user ID is required")
    @Positive(message = "Adjuster user ID must be positive")
    private Long adjusterId;
}
