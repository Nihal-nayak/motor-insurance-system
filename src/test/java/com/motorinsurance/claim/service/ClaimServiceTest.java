
package com.motorinsurance.claim.service;

// DTOs used for submitting an FNOL request and receiving the registration response.
import com.motorinsurance.claim.dto.ClaimRegistrationResponseDto;
import com.motorinsurance.claim.dto.ClaimResponseDto;
import com.motorinsurance.claim.dto.CreateClaimRequestDto;

// Claim entity and lifecycle status.
import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.enums.ClaimStatus;

// Claim mapper and repository dependencies.
import com.motorinsurance.claim.mapper.ClaimMapper;
import com.motorinsurance.claim.repository.ClaimRepository;

// Policy validation request and response DTOs.
import com.motorinsurance.policy.dto.PolicyValidationRequestDto;
import com.motorinsurance.policy.dto.PolicyValidationResponseDto;

// Policy entity, validation enum, repository and service.
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.enums.PolicyValidationStatus;
import com.motorinsurance.policy.repository.PolicyRepository;
import com.motorinsurance.policy.service.PolicyValidationService;

// JUnit 5 testing annotations.
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

// Mockito utilities for mocking dependencies and capturing method arguments.
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

// Java utility classes.
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

// Static imports for assertions and Mockito operations.
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ClaimService.
 *
 * These tests verify the First Notice of Loss (FNOL) registration workflow.
 * Mockito is used to isolate ClaimService from the database and other services.
 *
 * The tests also verify an important insurance business rule:
 * A customer-reported accident must be registered even when preliminary
 * policy validation returns NOT_ELIGIBLE or MANUAL_REVIEW_REQUIRED.
 */
@ExtendWith(MockitoExtension.class)
class ClaimServiceTest {

    // Mock repository responsible for saving and retrieving claims.
    @Mock
    private ClaimRepository claimRepository;

    // Mock mapper responsible for converting Claim entities into response DTOs.
    @Mock
    private ClaimMapper claimMapper;

    // Mock repository used to retrieve the policy associated with the FNOL.
    @Mock
    private PolicyRepository policyRepository;

    // Mock service responsible for preliminary policy and coverage validation.
    @Mock
    private PolicyValidationService policyValidationService;

    // Mock policy entity returned by the policy repository.
    @Mock
    private Policy policy;

    // Mock response containing the preliminary policy validation result.
    @Mock
    private PolicyValidationResponseDto validationResponse;

    // Mock response DTO representing the registered claim.
    @Mock
    private ClaimResponseDto claimResponse;

    // Injects all the mocked dependencies into ClaimService.
    @InjectMocks
    private ClaimService claimService;

    // Reusable request object containing sample FNOL details.
    private CreateClaimRequestDto request;

    /**
     * Runs before every test.
     *
     * Prepares common request data and configures mock behaviour
     * so that individual tests can focus on their specific scenarios.
     */
    @BeforeEach
    void setUp() {

        // Prepare a sample First Notice of Loss request.
        request = CreateClaimRequestDto.builder()
                .policyNumber("POL-1001")
                .vehicleId(1L)
                .incidentDate(
                        LocalDateTime.of(2026, 6, 15, 14, 30)
                )
                .incidentLocation("Bengaluru")
                .incidentDescription("Front bumper damage")
                .incidentType("ACCIDENT")
                .coverageType("OWN_DAMAGE")
                .reportedLoss(new BigDecimal("25000.00"))
                .build();

        // Simulate finding an existing policy using its policy number.
        when(policyRepository.findByPolicyNumber("POL-1001"))
                .thenReturn(Optional.of(policy));

        // Return policy ID 1 when ClaimService accesses the policy entity.
        when(policy.getId()).thenReturn(1L);

        // Simulate successful execution of the policy validation service.
        // Individual tests override the validation status when required.
        when(policyValidationService.validatePolicy(
                any(PolicyValidationRequestDto.class)))
                .thenReturn(validationResponse);

        // Simulate saving the Claim entity.
        // Mockito returns the same entity passed to the repository.
        when(claimRepository.save(any(Claim.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        // Simulate conversion of the saved Claim entity into a response DTO.
        when(claimMapper.toResponseDto(any(Claim.class)))
                .thenReturn(claimResponse);
    }


    /**
     * Test 1: Successful FNOL registration.
     *
     * Given:
     * - A valid policy exists.
     * - Policy validation returns a response.
     *
     * Expected:
     * - Claim registration succeeds.
     * - Claim details and policy validation results are returned.
     * - ClaimRepository.save() is called exactly once.
     */
    @Test
    void shouldRegisterClaimSuccessfully() {

        // Execute the FNOL registration operation.
        ClaimRegistrationResponseDto result =
                claimService.registerClaim(request);

        // Verify that a registration response is returned.
        assertNotNull(result);

        // Verify that the response contains the registered claim details.
        assertSame(claimResponse, result.getClaim());

        // Verify that the preliminary policy validation response is included.
        assertSame(validationResponse, result.getPolicyValidation());

        // Verify that the claim was saved exactly once.
        verify(claimRepository, times(1))
                .save(any(Claim.class));
    }


    /**
     * Test 2: FNOL registration when policy validation returns NOT_ELIGIBLE.
     *
     * Important business rule:
     * Preliminary policy ineligibility must not prevent recording
     * the customer's accident report.
     *
     * Expected:
     * - The FNOL is still registered.
     * - NOT_ELIGIBLE is included in the response.
     * - The claim is saved in the database.
     */
    @Test
    void shouldRegisterClaimWhenPolicyIsNotEligible() {

        // Simulate a preliminary policy validation failure.
        when(validationResponse.getValidationStatus())
                .thenReturn(PolicyValidationStatus.NOT_ELIGIBLE);

        // Register the FNOL despite the preliminary validation result.
        ClaimRegistrationResponseDto result =
                claimService.registerClaim(request);

        // Verify that registration was successful.
        assertNotNull(result);

        // Verify that the original policy validation result is preserved.
        assertEquals(
                PolicyValidationStatus.NOT_ELIGIBLE,
                result.getPolicyValidation().getValidationStatus()
        );

        // Verify that the FNOL was still saved.
        verify(claimRepository, times(1))
                .save(any(Claim.class));
    }

    /**
     * Test 3: FNOL registration when manual review is required.
     *
     * Expected:
     * - The customer accident report is still registered.
     * - MANUAL_REVIEW_REQUIRED is preserved in the response.
     * - The claim is saved for subsequent human review.
     */
    @Test
    void shouldRegisterClaimWhenManualReviewIsRequired() {

        // Simulate a policy validation result requiring manual review.
        when(validationResponse.getValidationStatus())
                .thenReturn(
                        PolicyValidationStatus.MANUAL_REVIEW_REQUIRED
                );

        // Register the FNOL without blocking the customer report.
        ClaimRegistrationResponseDto result =
                claimService.registerClaim(request);

        // Verify that the registration response exists.
        assertNotNull(result);

        // Verify that the manual review status is preserved.
        assertEquals(
                PolicyValidationStatus.MANUAL_REVIEW_REQUIRED,
                result.getPolicyValidation().getValidationStatus()
        );

        // Verify that the claim was saved despite manual review being required.
        verify(claimRepository, times(1))
                .save(any(Claim.class));
    }

    /**
     * Test 4: Verify the initial lifecycle status of a registered claim.
     *
     * Every newly registered FNOL must begin with FNOL_RECEIVED.
     * Policy validation must not directly change the claim lifecycle status.
     *
     * ArgumentCaptor captures the Claim entity passed to save()
     * so that we can inspect its actual values.
     */
    @Test
    void shouldSetInitialClaimStatusToFnolReceived() {

        // Execute the registration operation.
        claimService.registerClaim(request);

        // Create an ArgumentCaptor to capture the Claim entity.
        ArgumentCaptor<Claim> claimCaptor =
                ArgumentCaptor.forClass(Claim.class);

        // Capture the entity passed to the repository's save() method.
        verify(claimRepository).save(claimCaptor.capture());

        // Retrieve the captured Claim entity.
        Claim savedClaim = claimCaptor.getValue();

        // Verify that every newly registered claim starts as FNOL_RECEIVED.
        assertEquals(
                ClaimStatus.FNOL_RECEIVED,
                savedClaim.getStatus()
        );
    }

    /**
     * Test 5: Verify that the registered claim is associated
     * with the correct policy.
     *
     * Expected:
     * - The claim must contain the ID of the retrieved policy.
     * - The generated claim number must follow our CLM- prefix convention.
     */
    @Test
    void shouldAssociateClaimWithCorrectPolicy() {

        // Execute the registration operation.
        claimService.registerClaim(request);

        // Capture the Claim entity passed to the repository.
        ArgumentCaptor<Claim> claimCaptor =
                ArgumentCaptor.forClass(Claim.class);

        verify(claimRepository).save(claimCaptor.capture());

        // Retrieve the entity that was prepared for database persistence.
        Claim savedClaim = claimCaptor.getValue();

        // Verify that the claim references the correct policy ID.
        assertEquals(1L, savedClaim.getPolicyId());

        // Verify that the generated claim number follows our naming convention.
        assertTrue(savedClaim.getClaimNumber().startsWith("CLM-"));
    }
}
