
package com.motorinsurance.policy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * Represents an exclusion rule defined in an insurance policy.
 *
 * Each rule identifies an incident type that is excluded
 * from the associated insurance coverage.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CoverageExclusionDto {

    /** Unique identifier for the exclusion rule. */
    private String code;

    /** Human-readable explanation of the exclusion. */
    private String description;

    /** Incident types to which this exclusion applies. */
    private List<String> incidentTypes;
}
