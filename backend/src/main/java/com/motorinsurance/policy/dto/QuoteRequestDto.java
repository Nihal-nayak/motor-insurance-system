package com.motorinsurance.policy.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Request payload for generating an insurance quote.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class QuoteRequestDto {

    @NotNull(message = "Vehicle ID is required")
    @Positive(message = "Vehicle ID must be positive")
    private Long vehicleId;

    @NotBlank(message = "Coverage type is required")
    private String coverageType;

    /**
     * Optional custom Insured Declared Value (IDV).
     * If omitted, the vehicle's default IDV is used.
     */
    private BigDecimal insuredDeclaredValue;
}
