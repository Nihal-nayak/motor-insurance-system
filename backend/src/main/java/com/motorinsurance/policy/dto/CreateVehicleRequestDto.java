package com.motorinsurance.policy.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Year;

/**
 * Request payload for registering a new vehicle in MotorSure.
 *
 * Submitted by an authenticated POLICYHOLDER.
 * Note: customerId is NEVER accepted from the request payload to prevent IDOR attacks.
 * It is derived strictly on the server from the authenticated session.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateVehicleRequestDto {

    /**
     * Vehicle license plate / registration number.
     * Normalized to uppercase on persistence.
     * Must be between 4 and 30 characters.
     */
    @NotBlank(message = "Registration number is required")
    @Size(min = 4, max = 30, message = "Registration number must be between 4 and 30 characters")
    private String registrationNumber;

    /**
     * Vehicle manufacturer (e.g., Hyundai, Maruti Suzuki, Honda).
     * Maximum 80 characters matching MySQL schema.
     */
    @NotBlank(message = "Vehicle make is required")
    @Size(max = 80, message = "Vehicle make cannot exceed 80 characters")
    private String make;

    /**
     * Vehicle model name (e.g., i20, Swift, City).
     * Maximum 80 characters matching MySQL schema.
     */
    @NotBlank(message = "Vehicle model is required")
    @Size(max = 80, message = "Vehicle model cannot exceed 80 characters")
    private String model;

    /**
     * Year of manufacture.
     * Cannot be earlier than 1990 and cannot be later than the current calendar year.
     */
    @NotNull(message = "Manufacture year is required")
    @Min(value = 1990, message = "Manufacture year must not be earlier than 1990")
    private Integer manufactureYear;

    /**
     * Dynamic bean validation rule: ensures manufacture year is not in the future.
     * Evaluated automatically by Jakarta Bean Validation without hardcoding the year.
     *
     * @return true if valid (not future), false otherwise
     */
    @AssertTrue(message = "Manufacture year cannot be in the future")
    public boolean isManufactureYearNotFuture() {
        if (manufactureYear == null) {
            return true; // Let @NotNull handle null check
        }
        return manufactureYear <= Year.now().getValue();
    }
}
