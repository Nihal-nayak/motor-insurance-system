package com.motorinsurance.policy.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * Represents vehicle details exposed to customers for insurance quotes and policy issuance.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class VehicleResponseDto {

    private Long vehicleId;
    private Long ownerCustomerId;
    private String registrationNumber;
    private String make;
    private String model;
    private Integer year;
    private BigDecimal defaultInsuredDeclaredValue;
    private String fuelType;
}
