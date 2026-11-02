package com.motorinsurance.claim.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Captures the information submitted by a customer
 * when reporting a motor vehicle accident (FNOL).
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateClaimRequestDto {

    // Policy under which the customer is reporting the accident.
    @NotBlank
    private String policyNumber;

    // Vehicle associated with the insurance policy.
    @NotNull
    @Positive
    private Long vehicleId;

    // Date and time when the accident occurred.
    @NotNull
    private LocalDateTime incidentDate;

    // Location where the accident occurred.
    @NotBlank
    private String incidentLocation;

    // Description of the accident.
    @NotBlank
    private String incidentDescription;

    // Type of incident, such as ACCIDENT or THEFT.
    @NotBlank
    private String incidentType;

    // Coverage being claimed, such as OWN_DAMAGE.
    @NotBlank
    private String coverageType;

    // Estimated financial loss reported by the customer.
    @NotNull
    @DecimalMin(value = "0.01")
    private BigDecimal reportedLoss;
}