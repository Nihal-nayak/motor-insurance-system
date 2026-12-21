package com.motorinsurance.policy.dto;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.time.Year;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CreateVehicleRequestDtoTest {

    private Validator validator;

    @BeforeEach
    void setUp() {
        try (ValidatorFactory factory = Validation.buildDefaultValidatorFactory()) {
            validator = factory.getValidator();
        }
    }

    private CreateVehicleRequestDto buildValidDto() {
        return CreateVehicleRequestDto.builder()
                .registrationNumber("KA-01-AB-1234")
                .make("Hyundai")
                .model("i20")
                .manufactureYear(2022)
                .build();
    }

    @Test
    @DisplayName("Valid DTO passes all validation rules")
    void shouldPassValidationWithValidData() {
        CreateVehicleRequestDto dto = buildValidDto();
        Set<ConstraintViolation<CreateVehicleRequestDto>> violations = validator.validate(dto);
        assertTrue(violations.isEmpty(), "Expected no violations for valid DTO");
    }

    @Test
    @DisplayName("Current calendar year is accepted as valid manufacture year")
    void shouldAcceptCurrentYear() {
        CreateVehicleRequestDto dto = buildValidDto();
        dto.setManufactureYear(Year.now().getValue());
        Set<ConstraintViolation<CreateVehicleRequestDto>> violations = validator.validate(dto);
        assertTrue(violations.isEmpty(), "Current year should be accepted");
    }

    @Test
    @DisplayName("Manufacture year in the future fails validation")
    void shouldFailWhenManufactureYearIsInFuture() {
        CreateVehicleRequestDto dto = buildValidDto();
        dto.setManufactureYear(Year.now().getValue() + 1);

        Set<ConstraintViolation<CreateVehicleRequestDto>> violations = validator.validate(dto);
        assertFalse(violations.isEmpty(), "Future year should trigger validation failure");
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().contains("cannot be in the future")));
    }

    @Test
    @DisplayName("Manufacture year earlier than 1990 fails validation")
    void shouldFailWhenManufactureYearIsEarlierThan1990() {
        CreateVehicleRequestDto dto = buildValidDto();
        dto.setManufactureYear(1989);

        Set<ConstraintViolation<CreateVehicleRequestDto>> violations = validator.validate(dto);
        assertFalse(violations.isEmpty(), "Year earlier than 1990 should trigger validation failure");
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().contains("not be earlier than 1990")));
    }

    @Test
    @DisplayName("Null manufacture year fails validation")
    void shouldFailWhenManufactureYearIsNull() {
        CreateVehicleRequestDto dto = buildValidDto();
        dto.setManufactureYear(null);

        Set<ConstraintViolation<CreateVehicleRequestDto>> violations = validator.validate(dto);
        assertFalse(violations.isEmpty(), "Null manufacture year should fail validation");
        assertTrue(violations.stream().anyMatch(v -> v.getMessage().contains("Manufacture year is required")));
    }

    @Test
    @DisplayName("Blank registration number fails validation")
    void shouldFailWhenRegistrationNumberIsBlank() {
        CreateVehicleRequestDto dto = buildValidDto();
        dto.setRegistrationNumber("   ");

        Set<ConstraintViolation<CreateVehicleRequestDto>> violations = validator.validate(dto);
        assertFalse(violations.isEmpty(), "Blank registration number should fail validation");
    }

    @Test
    @DisplayName("Registration number shorter than 4 characters fails validation")
    void shouldFailWhenRegistrationNumberIsTooShort() {
        CreateVehicleRequestDto dto = buildValidDto();
        dto.setRegistrationNumber("AB");

        Set<ConstraintViolation<CreateVehicleRequestDto>> violations = validator.validate(dto);
        assertFalse(violations.isEmpty(), "Registration number < 4 chars should fail validation");
    }

    @Test
    @DisplayName("Registration number longer than 30 characters fails validation")
    void shouldFailWhenRegistrationNumberIsTooLong() {
        CreateVehicleRequestDto dto = buildValidDto();
        dto.setRegistrationNumber("A".repeat(31));

        Set<ConstraintViolation<CreateVehicleRequestDto>> violations = validator.validate(dto);
        assertFalse(violations.isEmpty(), "Registration number > 30 chars should fail validation");
    }

    @Test
    @DisplayName("Blank make fails validation")
    void shouldFailWhenMakeIsBlank() {
        CreateVehicleRequestDto dto = buildValidDto();
        dto.setMake("");

        Set<ConstraintViolation<CreateVehicleRequestDto>> violations = validator.validate(dto);
        assertFalse(violations.isEmpty(), "Blank make should fail validation");
    }

    @Test
    @DisplayName("Make longer than 80 characters fails validation")
    void shouldFailWhenMakeIsTooLong() {
        CreateVehicleRequestDto dto = buildValidDto();
        dto.setMake("A".repeat(81));

        Set<ConstraintViolation<CreateVehicleRequestDto>> violations = validator.validate(dto);
        assertFalse(violations.isEmpty(), "Make > 80 chars should fail validation");
    }

    @Test
    @DisplayName("Blank model fails validation")
    void shouldFailWhenModelIsBlank() {
        CreateVehicleRequestDto dto = buildValidDto();
        dto.setModel("");

        Set<ConstraintViolation<CreateVehicleRequestDto>> violations = validator.validate(dto);
        assertFalse(violations.isEmpty(), "Blank model should fail validation");
    }

    @Test
    @DisplayName("Model longer than 80 characters fails validation")
    void shouldFailWhenModelIsTooLong() {
        CreateVehicleRequestDto dto = buildValidDto();
        dto.setModel("M".repeat(81));

        Set<ConstraintViolation<CreateVehicleRequestDto>> violations = validator.validate(dto);
        assertFalse(violations.isEmpty(), "Model > 80 chars should fail validation");
    }
}
