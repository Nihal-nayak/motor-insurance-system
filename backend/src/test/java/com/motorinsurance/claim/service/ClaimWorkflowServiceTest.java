
package com.motorinsurance.claim.service;

import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.enums.ClaimStatus;
import com.motorinsurance.claim.exception.ClaimNotFoundException;
import com.motorinsurance.claim.exception.InvalidClaimStatusTransitionException;
import com.motorinsurance.claim.repository.ClaimRepository;
import com.motorinsurance.audit.service.AuditLogService;
import com.motorinsurance.user.service.UserService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/**
 * Unit tests for ClaimWorkflowService.
 *
 * Verifies valid and invalid claim lifecycle transitions.
 * Mockito isolates the service from the actual MySQL database.
 */
@ExtendWith(MockitoExtension.class)
class ClaimWorkflowServiceTest {

    // Mock repository to simulate database operations.
    @Mock
    private ClaimRepository claimRepository;

    @Mock
    private UserService userService;

    @Mock
    private AuditLogService auditLogService;

    // Inject the mocked repository into the workflow service.
    @InjectMocks
    private ClaimWorkflowService claimWorkflowService;

    // Reusable claim object for testing.
    private Claim claim;

    /**
     * Creates a fresh sample claim before every test.
     */
    @BeforeEach
    void setUp() {

        // Create a claim in its initial FNOL status.
        claim = Claim.builder()
                .id(1L)
                .claimNumber("CLM-TEST-001")
                .policyId(1L)
                .status(ClaimStatus.FNOL_RECEIVED)
                .build();
    }

    /**
     * Stubs the repository to return the existing sample claim.
     */
    private void stubExistingClaim() {

        when(claimRepository.findByClaimNumber("CLM-TEST-001"))
                .thenReturn(Optional.of(claim));
    }

    /**
     * Stubs the repository save operation.
     * Used only by tests that perform valid transitions.
     */
    private void stubSave() {

        when(claimRepository.save(any(Claim.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
    }

    /**
     * Test 1: FNOL_RECEIVED can transition to UNDER_REVIEW.
     */
    @Test
    void shouldAllowFnolReceivedToUnderReview() {

        stubExistingClaim();
        stubSave();

        Claim result = claimWorkflowService.updateClaimStatus(
                "CLM-TEST-001",
                ClaimStatus.UNDER_REVIEW
        );

        assertEquals(ClaimStatus.UNDER_REVIEW, result.getStatus());
        verify(claimRepository).save(claim);
    }

    /**
     * Test 2: UNDER_REVIEW can transition to INVESTIGATION.
     */
    @Test
    void shouldAllowUnderReviewToInvestigation() {

        stubExistingClaim();
        stubSave();

        claim.setStatus(ClaimStatus.UNDER_REVIEW);

        Claim result = claimWorkflowService.updateClaimStatus(
                "CLM-TEST-001",
                ClaimStatus.INVESTIGATION
        );

        assertEquals(ClaimStatus.INVESTIGATION, result.getStatus());
        verify(claimRepository).save(claim);
    }

    /**
     * Test 3: INVESTIGATION can transition to APPROVED.
     */
    @Test
    void shouldAllowInvestigationToApproved() {

        stubExistingClaim();
        stubSave();

        claim.setStatus(ClaimStatus.INVESTIGATION);

        Claim result = claimWorkflowService.updateClaimStatus(
                "CLM-TEST-001",
                ClaimStatus.APPROVED
        );

        assertEquals(ClaimStatus.APPROVED, result.getStatus());
        verify(claimRepository).save(claim);
    }

    /**
     * Test 4: FNOL_RECEIVED cannot transition directly to SETTLED.
     */
    @Test
    void shouldRejectFnolReceivedToSettled() {

        stubExistingClaim();

        assertThrows(
                InvalidClaimStatusTransitionException.class,
                () -> claimWorkflowService.updateClaimStatus(
                        "CLM-TEST-001",
                        ClaimStatus.SETTLED
                )
        );

        verify(claimRepository, never()).save(any(Claim.class));
    }

    /**
     * Test 5: CLOSED claims cannot transition back to UNDER_REVIEW.
     */
    @Test
    void shouldRejectClosedToUnderReview() {

        stubExistingClaim();

        claim.setStatus(ClaimStatus.CLOSED);

        assertThrows(
                InvalidClaimStatusTransitionException.class,
                () -> claimWorkflowService.updateClaimStatus(
                        "CLM-TEST-001",
                        ClaimStatus.UNDER_REVIEW
                )
        );

        verify(claimRepository, never()).save(any(Claim.class));
    }

    /**
     * Test 6: An unknown claim number should throw ClaimNotFoundException.
     */
    @Test
    void shouldThrowExceptionWhenClaimDoesNotExist() {

        // Simulate a claim number that does not exist.
        when(claimRepository.findByClaimNumber("CLM-UNKNOWN"))
                .thenReturn(Optional.empty());

        assertThrows(
                ClaimNotFoundException.class,
                () -> claimWorkflowService.updateClaimStatus(
                        "CLM-UNKNOWN",
                        ClaimStatus.UNDER_REVIEW
                )
        );

        verify(claimRepository, never()).save(any(Claim.class));
    }

    /**
     * Test 7: APPROVED can transition to SETTLEMENT_PENDING.
     */
    @Test
    void shouldAllowApprovedToSettlementPending() {
        stubExistingClaim();
        stubSave();

        claim.setStatus(ClaimStatus.APPROVED);

        Claim result = claimWorkflowService.updateClaimStatus(
                "CLM-TEST-001",
                ClaimStatus.SETTLEMENT_PENDING
        );

        assertEquals(ClaimStatus.SETTLEMENT_PENDING, result.getStatus());
        verify(claimRepository).save(claim);
    }

    /**
     * Test 8: SETTLEMENT_PENDING can transition to SETTLED.
     */
    @Test
    void shouldAllowSettlementPendingToSettled() {
        stubExistingClaim();
        stubSave();

        claim.setStatus(ClaimStatus.SETTLEMENT_PENDING);

        Claim result = claimWorkflowService.updateClaimStatus(
                "CLM-TEST-001",
                ClaimStatus.SETTLED
        );

        assertEquals(ClaimStatus.SETTLED, result.getStatus());
        verify(claimRepository).save(claim);
    }

    /**
     * Test 9: SETTLED can transition to CLOSED.
     */
    @Test
    void shouldAllowSettledToClosed() {
        stubExistingClaim();
        stubSave();

        claim.setStatus(ClaimStatus.SETTLED);

        Claim result = claimWorkflowService.updateClaimStatus(
                "CLM-TEST-001",
                ClaimStatus.CLOSED
        );

        assertEquals(ClaimStatus.CLOSED, result.getStatus());
        verify(claimRepository).save(claim);
    }

    /**
     * Test 10: REJECTED can transition to CLOSED.
     */
    @Test
    void shouldAllowRejectedToClosed() {
        stubExistingClaim();
        stubSave();

        claim.setStatus(ClaimStatus.REJECTED);

        Claim result = claimWorkflowService.updateClaimStatus(
                "CLM-TEST-001",
                ClaimStatus.CLOSED
        );

        assertEquals(ClaimStatus.CLOSED, result.getStatus());
        verify(claimRepository).save(claim);
    }

    /**
     * Test 11: SETTLEMENT_PENDING cannot transition directly to CLOSED.
     */
    @Test
    void shouldRejectSettlementPendingToClosed() {
        stubExistingClaim();

        claim.setStatus(ClaimStatus.SETTLEMENT_PENDING);

        assertThrows(
                InvalidClaimStatusTransitionException.class,
                () -> claimWorkflowService.updateClaimStatus(
                        "CLM-TEST-001",
                        ClaimStatus.CLOSED
                )
        );

        verify(claimRepository, never()).save(any(Claim.class));
    }
}
