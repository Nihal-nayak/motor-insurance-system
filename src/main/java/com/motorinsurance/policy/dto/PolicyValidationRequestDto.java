
package com.motorinsurance.policy.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Contains the information required to perform preliminary
 * insurance policy validation for a reported accident.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class PolicyValidationRequestDto {

    @NotBlank(message = "Policy number is required")
    private String policyNumber;

    @NotNull(message = "Vehicle ID is required")
    @Positive(message = "Vehicle ID must be positive")
    private Long vehicleId;

    @NotNull(message = "Accident date is required")
    private LocalDate accidentDate;

    @NotBlank(message = "Incident type is required")
    private String incidentType;

    @NotBlank(message = "Coverage type is required")
    private String coverageType;

    @NotNull(message = "Reported loss amount is required")
    @DecimalMin(
            value = "0.01",
            message = "Reported loss must be greater than zero"
    )
    private BigDecimal reportedLoss;
}
