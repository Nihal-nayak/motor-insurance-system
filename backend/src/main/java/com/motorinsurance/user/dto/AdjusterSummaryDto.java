package com.motorinsurance.user.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/**
 * Minimal data transfer object representing an active adjuster for administrative assignment views.
 * Contains only the internal ID and human-readable full name.
 * Never exposes email addresses, password hashes, or other sensitive user data.
 */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class AdjusterSummaryDto {

    /** Internal numeric user ID used for claim assignment. */
    private Long id;

    /** Human-readable full name of the adjuster. */
    private String fullName;
}
