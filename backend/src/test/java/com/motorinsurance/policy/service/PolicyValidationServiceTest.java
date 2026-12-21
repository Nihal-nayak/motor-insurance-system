
package com.motorinsurance.policy.service;

import com.motorinsurance.policy.dto.PolicyValidationRequestDto;
import com.motorinsurance.policy.dto.PolicyValidationResponseDto;
import com.motorinsurance.policy.dto.CoverageExclusionDto;
import com.motorinsurance.policy.entity.Coverage;
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.enums.PolicyValidationStatus;
import com.motorinsurance.policy.exception.PolicyNotFoundException;
import com.motorinsurance.policy.repository.CoverageRepository;
import com.motorinsurance.policy.repository.PolicyRepository;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

/**
 * Unit tests for PolicyValidationService.
 *
 * JUnit 5 executes the tests, while Mockito simulates
 * repository and ObjectMapper dependencies.
 */
@ExtendWith(MockitoExtension.class)
class PolicyValidationServiceTest {

    @Mock
    private PolicyRepository policyRepository;

    @Mock
    private CoverageRepository coverageRepository;

    @Mock
    private ObjectMapper objectMapper;

    @InjectMocks
    private PolicyValidationService policyValidationService;

    /**
     * Verifies that a valid policy and insured vehicle
     * produce an eligible-for-review result.
     */
    @Test
    void shouldReturnEligibleForReviewWhenPolicyAndVehicleAreValid() {

        // ARRANGE: Prepare sample policy data.
        Policy policy = Policy.builder()
                .id(1L)
                .policyNumber("POL-1001")
                .vehicleId(1L)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .status("ACTIVE")
                .build();

        // ARRANGE: Prepare sample coverage data.
        Coverage coverage = Coverage.builder()
                .id(1L)
                .policyId(1L)
                .coverageType("OWN_DAMAGE")
                .limitAmount(new BigDecimal("300000.00"))
                .deductibleAmount(new BigDecimal("2000.00"))
                .exclusionsJson(null)
                .build();

        // ARRANGE: Prepare the validation request.
        PolicyValidationRequestDto request =
                PolicyValidationRequestDto.builder()
                        .policyNumber("POL-1001")
                        .vehicleId(1L)
                        .accidentDate(LocalDate.of(2026, 6, 15))
                        .incidentType("ACCIDENT")
                        .coverageType("OWN_DAMAGE")
                        .reportedLoss(new BigDecimal("25000.00"))
                        .build();

        when(policyRepository.findByPolicyNumber("POL-1001"))
                .thenReturn(Optional.of(policy));

        when(coverageRepository.findByPolicyId(1L))
                .thenReturn(List.of(coverage));

        // ACT
        PolicyValidationResponseDto response =
                policyValidationService.validatePolicy(request);

        // ASSERT
        assertEquals(
                PolicyValidationStatus.ELIGIBLE_FOR_REVIEW,
                response.getValidationStatus()
        );

        assertEquals(
                new BigDecimal("23000.00"),
                response.getEstimatedPayableAmount()
        );
    }

    /**
     * Verifies that a PolicyNotFoundException is thrown
     * when the requested policy does not exist.
     */
    @Test
    void shouldThrowExceptionWhenPolicyDoesNotExist() {

        PolicyValidationRequestDto request =
                PolicyValidationRequestDto.builder()
                        .policyNumber("POL-9999")
                        .vehicleId(1L)
                        .accidentDate(LocalDate.of(2026, 6, 15))
                        .incidentType("ACCIDENT")
                        .coverageType("OWN_DAMAGE")
                        .reportedLoss(new BigDecimal("25000.00"))
                        .build();

        when(policyRepository.findByPolicyNumber("POL-9999"))
                .thenReturn(Optional.empty());

        assertThrows(
                PolicyNotFoundException.class,
                () -> policyValidationService.validatePolicy(request)
        );
    }

    /**
     * Verifies that an accident outside the policy period
     * is marked as NOT_ELIGIBLE.
     */
    @Test
    void shouldReturnNotEligibleWhenAccidentDateIsOutsidePolicyPeriod() {

        Policy policy = Policy.builder()
                .id(1L)
                .policyNumber("POL-1001")
                .vehicleId(1L)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .status("ACTIVE")
                .build();

        PolicyValidationRequestDto request =
                PolicyValidationRequestDto.builder()
                        .policyNumber("POL-1001")
                        .vehicleId(1L)
                        .accidentDate(LocalDate.of(2025, 12, 15))
                        .incidentType("ACCIDENT")
                        .coverageType("OWN_DAMAGE")
                        .reportedLoss(new BigDecimal("25000.00"))
                        .build();

        when(policyRepository.findByPolicyNumber("POL-1001"))
                .thenReturn(Optional.of(policy));

        PolicyValidationResponseDto response =
                policyValidationService.validatePolicy(request);

        assertEquals(
                PolicyValidationStatus.NOT_ELIGIBLE,
                response.getValidationStatus()
        );
    }

    /**
     * Verifies that a policy cannot be used for a different vehicle.
     */
    @Test
    void shouldReturnNotEligibleWhenVehicleDoesNotMatchPolicy() {

        Policy policy = Policy.builder()
                .id(1L)
                .policyNumber("POL-1001")
                .vehicleId(1L)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .status("ACTIVE")
                .build();

        PolicyValidationRequestDto request =
                PolicyValidationRequestDto.builder()
                        .policyNumber("POL-1001")
                        .vehicleId(2L)
                        .accidentDate(LocalDate.of(2026, 6, 15))
                        .incidentType("ACCIDENT")
                        .coverageType("OWN_DAMAGE")
                        .reportedLoss(new BigDecimal("25000.00"))
                        .build();

        when(policyRepository.findByPolicyNumber("POL-1001"))
                .thenReturn(Optional.of(policy));

        PolicyValidationResponseDto response =
                policyValidationService.validatePolicy(request);

        assertEquals(
                PolicyValidationStatus.NOT_ELIGIBLE,
                response.getValidationStatus()
        );
    }

    /**
     * Verifies that validation fails when the requested coverage
     * is not available under the policy.
     */
    @Test
    void shouldReturnNotEligibleWhenCoverageDoesNotExist() {

        Policy policy = Policy.builder()
                .id(1L)
                .policyNumber("POL-1001")
                .vehicleId(1L)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .status("ACTIVE")
                .build();

        PolicyValidationRequestDto request =
                PolicyValidationRequestDto.builder()
                        .policyNumber("POL-1001")
                        .vehicleId(1L)
                        .accidentDate(LocalDate.of(2026, 6, 15))
                        .incidentType("ACCIDENT")
                        .coverageType("THIRD_PARTY")
                        .reportedLoss(new BigDecimal("25000.00"))
                        .build();

        when(policyRepository.findByPolicyNumber("POL-1001"))
                .thenReturn(Optional.of(policy));

        when(coverageRepository.findByPolicyId(1L))
                .thenReturn(List.of());

        PolicyValidationResponseDto response =
                policyValidationService.validatePolicy(request);

        assertEquals(
                PolicyValidationStatus.NOT_ELIGIBLE,
                response.getValidationStatus()
        );
    }

    /**
     * Verifies that invalid exclusion JSON requires manual review.
     */
    @Test
    void shouldReturnManualReviewRequiredWhenExclusionJsonIsInvalid() {

        Policy policy = Policy.builder()
                .id(1L)
                .policyNumber("POL-1001")
                .vehicleId(1L)
                .status("ACTIVE")
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .build();

        Coverage coverage = Coverage.builder()
                .policyId(1L)
                .coverageType("OWN_DAMAGE")
                .limitAmount(new BigDecimal("300000"))
                .deductibleAmount(new BigDecimal("2000"))
                .exclusionsJson("{invalid json")
                .build();

        PolicyValidationRequestDto request =
                PolicyValidationRequestDto.builder()
                        .policyNumber("POL-1001")
                        .vehicleId(1L)
                        .accidentDate(LocalDate.of(2026, 6, 15))
                        .incidentType("ACCIDENT")
                        .coverageType("OWN_DAMAGE")
                        .reportedLoss(new BigDecimal("25000"))
                        .build();

        when(policyRepository.findByPolicyNumber("POL-1001"))
                .thenReturn(Optional.of(policy));

        when(coverageRepository.findByPolicyId(1L))
                .thenReturn(List.of(coverage));

        when(objectMapper.readValue(
                org.mockito.ArgumentMatchers.eq("{invalid json"),
                org.mockito.ArgumentMatchers.any(
                        tools.jackson.core.type.TypeReference.class
                )
        )).thenThrow(new tools.jackson.core.JacksonException("Invalid JSON") {});

        PolicyValidationResponseDto response =
                policyValidationService.validatePolicy(request);

        assertEquals(
                PolicyValidationStatus.MANUAL_REVIEW_REQUIRED,
                response.getValidationStatus()
        );
    }

    /**
     * Verifies that a matching policy exclusion makes the request
     * not eligible.
     */
    @Test
    void shouldReturnNotEligibleWhenIncidentMatchesPolicyExclusion() {

        Policy policy = Policy.builder()
                .id(1L)
                .policyNumber("POL-1001")
                .vehicleId(1L)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .status("ACTIVE")
                .build();

        CoverageExclusionDto exclusion = CoverageExclusionDto.builder()
                .code("EX-001")
                .description("Accident type excluded under this test policy")
                .incidentTypes(List.of("ACCIDENT"))
                .build();

        String exclusionsJson = """
                [
                  {
                    "code": "EX-001",
                    "description": "Accident type excluded under this test policy",
                    "incidentTypes": ["ACCIDENT"]
                  }
                ]
                """;

        Coverage coverage = Coverage.builder()
                .id(1L)
                .policyId(1L)
                .coverageType("OWN_DAMAGE")
                .limitAmount(new BigDecimal("300000.00"))
                .deductibleAmount(new BigDecimal("2000.00"))
                .exclusionsJson(exclusionsJson)
                .build();

        PolicyValidationRequestDto request =
                PolicyValidationRequestDto.builder()
                        .policyNumber("POL-1001")
                        .vehicleId(1L)
                        .accidentDate(LocalDate.of(2026, 6, 15))
                        .incidentType("ACCIDENT")
                        .coverageType("OWN_DAMAGE")
                        .reportedLoss(new BigDecimal("25000.00"))
                        .build();

        when(policyRepository.findByPolicyNumber("POL-1001"))
                .thenReturn(Optional.of(policy));

        when(coverageRepository.findByPolicyId(1L))
                .thenReturn(List.of(coverage));

        when(objectMapper.readValue(
                org.mockito.ArgumentMatchers.eq(exclusionsJson),
                org.mockito.ArgumentMatchers.any(
                        tools.jackson.core.type.TypeReference.class
                )
        )).thenReturn(List.of(exclusion));

        PolicyValidationResponseDto response =
                policyValidationService.validatePolicy(request);

        assertEquals(
                PolicyValidationStatus.NOT_ELIGIBLE,
                response.getValidationStatus()
        );
    }

    /**
     * Verifies that a cancelled policy cannot be used
     * for insurance claim validation.
     */
    @Test
    void shouldReturnNotEligibleWhenPolicyIsCancelled() {

        Policy policy = Policy.builder()
                .id(1L)
                .policyNumber("POL-1001")
                .vehicleId(1L)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .status("CANCELLED")
                .build();

        PolicyValidationRequestDto request =
                PolicyValidationRequestDto.builder()
                        .policyNumber("POL-1001")
                        .vehicleId(1L)
                        .accidentDate(LocalDate.of(2026, 6, 15))
                        .incidentType("ACCIDENT")
                        .coverageType("OWN_DAMAGE")
                        .reportedLoss(new BigDecimal("25000.00"))
                        .build();

        when(policyRepository.findByPolicyNumber("POL-1001"))
                .thenReturn(Optional.of(policy));

        PolicyValidationResponseDto response =
                policyValidationService.validatePolicy(request);

        assertEquals(
                PolicyValidationStatus.NOT_ELIGIBLE,
                response.getValidationStatus()
        );
    }

    /**
     * Verifies that an expired policy cannot be used
     * for insurance claim validation.
     */
    @Test
    void shouldReturnNotEligibleWhenPolicyIsExpired() {

        Policy policy = Policy.builder()
                .id(1L)
                .policyNumber("POL-1001")
                .vehicleId(1L)
                .startDate(LocalDate.of(2025, 1, 1))
                .endDate(LocalDate.of(2025, 12, 31))
                .status("EXPIRED")
                .build();

        PolicyValidationRequestDto request =
                PolicyValidationRequestDto.builder()
                        .policyNumber("POL-1001")
                        .vehicleId(1L)
                        .accidentDate(LocalDate.of(2026, 6, 15))
                        .incidentType("ACCIDENT")
                        .coverageType("OWN_DAMAGE")
                        .reportedLoss(new BigDecimal("25000.00"))
                        .build();

        when(policyRepository.findByPolicyNumber("POL-1001"))
                .thenReturn(Optional.of(policy));

        PolicyValidationResponseDto response =
                policyValidationService.validatePolicy(request);

        assertEquals(
                PolicyValidationStatus.NOT_ELIGIBLE,
                response.getValidationStatus()
        );
    }

    /**
     * Verifies that a suspended policy cannot be used
     * for insurance claim validation.
     */
    @Test
    void shouldReturnNotEligibleWhenPolicyIsSuspended() {

        Policy policy = Policy.builder()
                .id(1L)
                .policyNumber("POL-1001")
                .vehicleId(1L)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .status("SUSPENDED")
                .build();

        PolicyValidationRequestDto request =
                PolicyValidationRequestDto.builder()
                        .policyNumber("POL-1001")
                        .vehicleId(1L)
                        .accidentDate(LocalDate.of(2026, 6, 15))
                        .incidentType("ACCIDENT")
                        .coverageType("OWN_DAMAGE")
                        .reportedLoss(new BigDecimal("25000.00"))
                        .build();

        when(policyRepository.findByPolicyNumber("POL-1001"))
                .thenReturn(Optional.of(policy));

        PolicyValidationResponseDto response =
                policyValidationService.validatePolicy(request);

        assertEquals(
                PolicyValidationStatus.NOT_ELIGIBLE,
                response.getValidationStatus()
        );
    }

    /**
     * Verifies that the payable amount is zero when
     * the deductible exceeds the reported loss.
     */
    @Test
    void shouldReturnZeroPayableAmountWhenDeductibleExceedsReportedLoss() {

        Policy policy = Policy.builder()
                .id(1L)
                .policyNumber("POL-1001")
                .vehicleId(1L)
                .startDate(LocalDate.of(2026, 1, 1))
                .endDate(LocalDate.of(2026, 12, 31))
                .status("ACTIVE")
                .build();

        Coverage coverage = Coverage.builder()
                .id(1L)
                .policyId(1L)
                .coverageType("OWN_DAMAGE")
                .limitAmount(new BigDecimal("300000.00"))
                .deductibleAmount(new BigDecimal("2000.00"))
                .exclusionsJson(null)
                .build();

        PolicyValidationRequestDto request =
                PolicyValidationRequestDto.builder()
                        .policyNumber("POL-1001")
                        .vehicleId(1L)
                        .accidentDate(LocalDate.of(2026, 6, 15))
                        .incidentType("ACCIDENT")
                        .coverageType("OWN_DAMAGE")
                        .reportedLoss(new BigDecimal("1000.00"))
                        .build();

        when(policyRepository.findByPolicyNumber("POL-1001"))
                .thenReturn(Optional.of(policy));

        when(coverageRepository.findByPolicyId(1L))
                .thenReturn(List.of(coverage));

        PolicyValidationResponseDto response =
                policyValidationService.validatePolicy(request);

        assertEquals(
                new BigDecimal("0"),
                response.getEstimatedPayableAmount()
        );
    }
}
