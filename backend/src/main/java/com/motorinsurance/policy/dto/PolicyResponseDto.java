
package com.motorinsurance.policy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Represents the policy information exposed through the REST API.
 *
 * Separates the external API response from the internal JPA entity,
 * allowing the entity to evolve without unnecessarily changing the API.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PolicyResponseDto {

    private Long id;
    private String policyNumber;
    private Long customerId;
    private Long vehicleId;
    private LocalDate startDate;
    private LocalDate endDate;
    private String status;
    private String currencyCode;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    /** Associated coverage details for this policy. */
    private List<CoverageResponseDto> coverages;
}

