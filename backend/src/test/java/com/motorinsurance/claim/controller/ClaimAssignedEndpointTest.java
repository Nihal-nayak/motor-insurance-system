package com.motorinsurance.claim.controller;

import com.motorinsurance.claim.dto.ClaimResponseDto;
import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.enums.ClaimStatus;
import com.motorinsurance.claim.mapper.ClaimMapper;
import com.motorinsurance.claim.repository.ClaimRepository;
import com.motorinsurance.claim.service.ClaimWorkflowService;
import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Targeted tests for GET /api/claims/assigned endpoint.
 *
 * Verifies:
 * 1. Adjuster retrieves their assigned claims.
 * 2. Adjuster cannot retrieve another adjuster's claims.
 * 3. Unassigned claims are not returned.
 * 4. Policyholder receives 403 (AccessDeniedException).
 * 5. Admin behavior is consistent with existing authorization design.
 */
@ExtendWith(MockitoExtension.class)
class ClaimAssignedEndpointTest {

    @Mock
    private ClaimRepository claimRepository;

    @Mock
    private ClaimMapper claimMapper;

    @InjectMocks
    private ClaimWorkflowService claimWorkflowService;

    private ClaimController claimController;

    private SecurityUser adjusterUser101;
    private SecurityUser adjusterUser102;
    private SecurityUser policyholderUser;
    private SecurityUser adminUser;

    private Claim claimAssignedTo101;
    private Claim claimAssignedTo102;
    private Claim unassignedClaim;
    private ClaimResponseDto claimResponseDto101;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        claimController = new ClaimController(null, claimWorkflowService, null, claimMapper);

        adjusterUser101 = new SecurityUser(User.builder().id(101L).email("adjuster101@test.com").role(UserRole.ADJUSTER).active(true).build());
        adjusterUser102 = new SecurityUser(User.builder().id(102L).email("adjuster102@test.com").role(UserRole.ADJUSTER).active(true).build());
        policyholderUser = new SecurityUser(User.builder().id(201L).email("policyholder@test.com").role(UserRole.POLICYHOLDER).active(true).build());
        adminUser = new SecurityUser(User.builder().id(999L).email("admin@test.com").role(UserRole.ADMIN).active(true).build());

        claimAssignedTo101 = Claim.builder()
                .id(1L)
                .claimNumber("CLM-1001")
                .policyId(10L)
                .incidentDate(LocalDateTime.now().minusDays(2))
                .reportedLoss(new BigDecimal("1500.00"))
                .status(ClaimStatus.UNDER_REVIEW)
                .assignedAdjusterId(101L)
                .build();

        claimAssignedTo102 = Claim.builder()
                .id(2L)
                .claimNumber("CLM-1002")
                .policyId(11L)
                .incidentDate(LocalDateTime.now().minusDays(3))
                .reportedLoss(new BigDecimal("2500.00"))
                .status(ClaimStatus.INVESTIGATION)
                .assignedAdjusterId(102L)
                .build();

        unassignedClaim = Claim.builder()
                .id(3L)
                .claimNumber("CLM-1003")
                .policyId(12L)
                .incidentDate(LocalDateTime.now().minusDays(1))
                .reportedLoss(new BigDecimal("3500.00"))
                .status(ClaimStatus.FNOL_RECEIVED)
                .assignedAdjusterId(null)
                .build();

        claimResponseDto101 = ClaimResponseDto.builder()
                .id(1L)
                .claimNumber("CLM-1001")
                .policyId(10L)
                .incidentDate(claimAssignedTo101.getIncidentDate())
                .reportedLoss(new BigDecimal("1500.00"))
                .status(ClaimStatus.UNDER_REVIEW)
                .assignedAdjusterId(101L)
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(SecurityUser user) {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("1. Adjuster retrieves their assigned claims successfully")
    void adjusterRetrievesTheirAssignedClaims() {
        authenticateAs(adjusterUser101);

        when(claimRepository.findByAssignedAdjusterId(101L)).thenReturn(List.of(claimAssignedTo101));
        when(claimMapper.toResponseDto(claimAssignedTo101)).thenReturn(claimResponseDto101);

        ResponseEntity<List<ClaimResponseDto>> response = claimController.listAssignedClaims();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals("CLM-1001", response.getBody().get(0).getClaimNumber());
        assertEquals(101L, response.getBody().get(0).getAssignedAdjusterId());
        verify(claimRepository).findByAssignedAdjusterId(101L);
    }

    @Test
    @DisplayName("2. Adjuster cannot retrieve another adjuster's claims")
    void adjusterCannotRetrieveAnotherAdjustersClaims() {
        // Authenticate as adjuster 101
        authenticateAs(adjusterUser101);

        // Even though adjuster 102 has assigned claims in the system, query is isolated to 101
        when(claimRepository.findByAssignedAdjusterId(101L)).thenReturn(List.of(claimAssignedTo101));
        when(claimMapper.toResponseDto(claimAssignedTo101)).thenReturn(claimResponseDto101);

        ResponseEntity<List<ClaimResponseDto>> response = claimController.listAssignedClaims();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals("CLM-1001", response.getBody().get(0).getClaimNumber());

        // Ensure 102's ID was never queried
        verify(claimRepository).findByAssignedAdjusterId(101L);
        verify(claimRepository, never()).findByAssignedAdjusterId(102L);
    }

    @Test
    @DisplayName("3. Unassigned claims are not returned when listing assigned claims")
    void unassignedClaimsAreNotReturned() {
        authenticateAs(adjusterUser101);

        // Adjuster 101 has 0 assigned claims
        when(claimRepository.findByAssignedAdjusterId(101L)).thenReturn(List.of());

        ResponseEntity<List<ClaimResponseDto>> response = claimController.listAssignedClaims();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty(), "Empty array returned when no claims are assigned");

        // Verify unassigned claims query was never called
        verify(claimRepository).findByAssignedAdjusterId(101L);
        verify(claimRepository, never()).findByAssignedAdjusterIdIsNull();
    }

    @Test
    @DisplayName("4. Policyholder receives 403 AccessDeniedException")
    void policyholderReceives403() {
        authenticateAs(policyholderUser);

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> claimController.listAssignedClaims()
        );

        assertTrue(exception.getMessage().contains("Only adjusters and administrators"));
        verify(claimRepository, never()).findByAssignedAdjusterId(any());
    }

    @Test
    @DisplayName("5. Admin behavior is consistent with existing authorization design")
    void adminCanAccessAssignedClaimsEndpoint() {
        authenticateAs(adminUser);

        when(claimRepository.findByAssignedAdjusterId(999L)).thenReturn(List.of());

        ResponseEntity<List<ClaimResponseDto>> response = claimController.listAssignedClaims();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
        verify(claimRepository).findByAssignedAdjusterId(999L);
    }
}
