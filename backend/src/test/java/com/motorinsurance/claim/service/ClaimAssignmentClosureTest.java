package com.motorinsurance.claim.service;

import com.motorinsurance.audit.service.AuditLogService;
import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.enums.ClaimStatus;
import com.motorinsurance.claim.exception.InvalidClaimStatusTransitionException;
import com.motorinsurance.claim.repository.ClaimRepository;
import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import com.motorinsurance.user.exception.UserValidationException;
import com.motorinsurance.user.service.UserService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests administrator assignment and claim closure rules.
 */
@ExtendWith(MockitoExtension.class)
class ClaimAssignmentClosureTest {

    @Mock
    private ClaimRepository claimRepository;

    @Mock
    private UserService userService;

    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private ClaimWorkflowService claimWorkflowService;

    private Claim claim;

    @BeforeEach
    void setUp() {
        claim = Claim.builder()
                .id(1L)
                .claimNumber("CLM-1001")
                .policyId(4L)
                .status(ClaimStatus.UNDER_REVIEW)
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void adminCanAssignAnActiveAdjuster() {
        authenticate(999L, UserRole.ADMIN);
        User adjuster = User.builder().id(101L).role(UserRole.ADJUSTER).active(true).build();

        when(claimRepository.findByClaimNumber("CLM-1001")).thenReturn(Optional.of(claim));
        when(userService.getActiveAdjuster(101L)).thenReturn(adjuster);
        when(claimRepository.save(any(Claim.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Claim result = claimWorkflowService.assignAdjuster("CLM-1001", 101L);

        assertEquals(101L, result.getAssignedAdjusterId());
        verify(auditLogService).record(eq(999L), eq(1L), eq("CLAIM_ASSIGNED"), any());
    }

    @Test
    void inactiveOrNonAdjusterAssignmentIsRejected() {
        authenticate(999L, UserRole.ADMIN);
        when(claimRepository.findByClaimNumber("CLM-1001")).thenReturn(Optional.of(claim));
        when(userService.getActiveAdjuster(50L))
                .thenThrow(new UserValidationException("User is not an authorized adjuster. User ID: 50"));

        assertThrows(UserValidationException.class,
                () -> claimWorkflowService.assignAdjuster("CLM-1001", 50L));

        verify(claimRepository, never()).save(any());
        verify(auditLogService, never()).record(any(), any(), any(), any());
    }

    @Test
    void nonAdminCannotAssignAnAdjuster() {
        authenticate(101L, UserRole.ADJUSTER);

        assertThrows(AccessDeniedException.class,
                () -> claimWorkflowService.assignAdjuster("CLM-1001", 101L));

        verify(claimRepository, never()).save(any());
    }

    @Test
    void adminCanListClaimsAwaitingAssignment() {
        authenticate(999L, UserRole.ADMIN);
        when(claimRepository.findByAssignedAdjusterIdIsNull()).thenReturn(List.of(claim));

        List<Claim> result = claimWorkflowService.listUnassignedClaims();

        assertEquals(1, result.size());
        assertEquals("CLM-1001", result.get(0).getClaimNumber());
    }

    @Test
    void nonAdminCannotListUnassignedClaims() {
        authenticate(101L, UserRole.ADJUSTER);

        assertThrows(AccessDeniedException.class,
                () -> claimWorkflowService.listUnassignedClaims());

        verify(claimRepository, never()).findByAssignedAdjusterIdIsNull();
    }

    @Test
    void adjusterRetrievesTheirAssignedClaims() {
        authenticate(101L, UserRole.ADJUSTER);
        claim.setAssignedAdjusterId(101L);
        when(claimRepository.findByAssignedAdjusterId(101L)).thenReturn(List.of(claim));

        List<Claim> result = claimWorkflowService.listAssignedClaims();

        assertEquals(1, result.size());
        assertEquals("CLM-1001", result.get(0).getClaimNumber());
        assertEquals(101L, result.get(0).getAssignedAdjusterId());
        verify(claimRepository).findByAssignedAdjusterId(101L);
    }

    @Test
    void adjusterCannotRetrieveAnotherAdjusterClaims() {
        authenticate(101L, UserRole.ADJUSTER);
        claim.setAssignedAdjusterId(101L);
        when(claimRepository.findByAssignedAdjusterId(101L)).thenReturn(List.of(claim));

        List<Claim> result = claimWorkflowService.listAssignedClaims();

        assertEquals(1, result.size());
        verify(claimRepository).findByAssignedAdjusterId(101L);
        verify(claimRepository, never()).findByAssignedAdjusterId(102L);
    }

    @Test
    void unassignedClaimsAreNotReturnedWhenListingAssignedClaims() {
        authenticate(101L, UserRole.ADJUSTER);
        when(claimRepository.findByAssignedAdjusterId(101L)).thenReturn(List.of());

        List<Claim> result = claimWorkflowService.listAssignedClaims();

        assertEquals(0, result.size());
        verify(claimRepository).findByAssignedAdjusterId(101L);
        verify(claimRepository, never()).findByAssignedAdjusterIdIsNull();
    }

    @Test
    void policyholderCannotListAssignedClaims() {
        authenticate(10L, UserRole.POLICYHOLDER);

        assertThrows(AccessDeniedException.class,
                () -> claimWorkflowService.listAssignedClaims());

        verify(claimRepository, never()).findByAssignedAdjusterId(any());
    }

    @Test
    void adminCanListAssignedClaimsConsistentWithAuthorizationDesign() {
        authenticate(999L, UserRole.ADMIN);
        Claim adminClaim = Claim.builder()
                .id(9L)
                .claimNumber("CLM-9001")
                .assignedAdjusterId(999L)
                .status(ClaimStatus.UNDER_REVIEW)
                .build();
        when(claimRepository.findByAssignedAdjusterId(999L)).thenReturn(List.of(adminClaim));

        List<Claim> result = claimWorkflowService.listAssignedClaims();

        assertEquals(1, result.size());
        assertEquals("CLM-9001", result.get(0).getClaimNumber());
        assertEquals(999L, result.get(0).getAssignedAdjusterId());
        verify(claimRepository).findByAssignedAdjusterId(999L);
    }

    @Test
    void rejectedClaimCanBeClosed() {
        authenticate(101L, UserRole.ADJUSTER);
        claim.setStatus(ClaimStatus.REJECTED);
        when(claimRepository.findByClaimNumber("CLM-1001")).thenReturn(Optional.of(claim));
        when(claimRepository.save(any(Claim.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Claim closed = claimWorkflowService.closeClaim("CLM-1001");

        assertEquals(ClaimStatus.CLOSED, closed.getStatus());
        verify(auditLogService).record(eq(101L), eq(1L), eq("CLAIM_CLOSED"), any());
    }

    @Test
    void settledClaimCanBeClosed() {
        authenticate(999L, UserRole.ADMIN);
        claim.setStatus(ClaimStatus.SETTLED);
        when(claimRepository.findByClaimNumber("CLM-1001")).thenReturn(Optional.of(claim));
        when(claimRepository.save(any(Claim.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Claim closed = claimWorkflowService.closeClaim("CLM-1001");

        assertEquals(ClaimStatus.CLOSED, closed.getStatus());
    }

    @Test
    void openClaimCannotBeClosed() {
        authenticate(999L, UserRole.ADMIN);
        claim.setStatus(ClaimStatus.INVESTIGATION);
        when(claimRepository.findByClaimNumber("CLM-1001")).thenReturn(Optional.of(claim));

        assertThrows(InvalidClaimStatusTransitionException.class,
                () -> claimWorkflowService.closeClaim("CLM-1001"));

        verify(auditLogService, never()).record(any(), any(), any(), any());
    }

    @Test
    void approvedClaimCannotBeClosed() {
        authenticate(999L, UserRole.ADMIN);
        claim.setStatus(ClaimStatus.APPROVED);
        when(claimRepository.findByClaimNumber("CLM-1001")).thenReturn(Optional.of(claim));

        assertThrows(InvalidClaimStatusTransitionException.class,
                () -> claimWorkflowService.closeClaim("CLM-1001"));

        verify(auditLogService, never()).record(any(), any(), any(), any());
    }

    @Test
    void closedClaimCannotBeClosedAgain() {
        authenticate(999L, UserRole.ADMIN);
        claim.setStatus(ClaimStatus.CLOSED);
        when(claimRepository.findByClaimNumber("CLM-1001")).thenReturn(Optional.of(claim));

        assertThrows(InvalidClaimStatusTransitionException.class,
                () -> claimWorkflowService.closeClaim("CLM-1001"));
    }

    private void authenticate(Long userId, UserRole role) {
        SecurityUser principal = new SecurityUser(User.builder()
                .id(userId)
                .email(role.name().toLowerCase() + "@test.com")
                .role(role)
                .active(true)
                .passwordHash("hash")
                .build());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal, null, principal.getAuthorities()
                )
        );
    }
}
