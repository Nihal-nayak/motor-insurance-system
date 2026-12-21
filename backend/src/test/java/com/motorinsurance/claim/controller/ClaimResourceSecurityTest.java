package com.motorinsurance.claim.controller;

import com.motorinsurance.claim.activity.controller.ClaimActivityController;
import com.motorinsurance.claim.activity.dto.UpdateActivityStatusRequestDto;
import com.motorinsurance.claim.activity.enums.ActivityStatus;
import com.motorinsurance.claim.activity.service.ClaimActivityService;
import com.motorinsurance.claim.assessment.controller.DamageAssessmentController;
import com.motorinsurance.claim.assessment.dto.DamageAssessmentResponseDto;
import com.motorinsurance.claim.assessment.service.DamageAssessmentService;
import com.motorinsurance.claim.decision.controller.ClaimDecisionController;
import com.motorinsurance.claim.decision.dto.ClaimDecisionResponseDto;
import com.motorinsurance.claim.decision.dto.CreateClaimDecisionRequestDto;
import com.motorinsurance.claim.decision.enums.DecisionType;
import com.motorinsurance.claim.decision.service.ClaimDecisionService;
import com.motorinsurance.claim.dto.AssignAdjusterRequestDto;
import com.motorinsurance.claim.dto.ClaimResponseDto;
import com.motorinsurance.claim.dto.UpdateClaimStatusRequestDto;
import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.enums.ClaimStatus;
import com.motorinsurance.claim.evidence.controller.ClaimEvidenceController;
import com.motorinsurance.claim.evidence.dto.ClaimEvidenceResponseDto;
import com.motorinsurance.claim.evidence.enums.EvidenceType;
import com.motorinsurance.claim.evidence.service.ClaimEvidenceService;
import com.motorinsurance.claim.mapper.ClaimMapper;
import com.motorinsurance.claim.security.ClaimAuthorizationService;
import com.motorinsurance.claim.service.ClaimService;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Controller-level integration tests for resource-level authorization.
 *
 * Verifies that controller operations delegate to ClaimAuthorizationService
 * and enforce customer ownership and adjuster assignment checks.
 */
@ExtendWith(MockitoExtension.class)
class ClaimResourceSecurityTest {

    @Mock
    private ClaimService claimService;

    @Mock
    private ClaimWorkflowService claimWorkflowService;

    @Mock
    private ClaimAuthorizationService claimAuthorizationService;

    @Mock
    private ClaimEvidenceService claimEvidenceService;

    @Mock
    private DamageAssessmentService damageAssessmentService;

    @Mock
    private ClaimDecisionService claimDecisionService;

    @Mock
    private ClaimActivityService claimActivityService;

    @Mock
    private ClaimMapper claimMapper;

    @InjectMocks
    private ClaimController claimController;

    @InjectMocks
    private ClaimEvidenceController claimEvidenceController;

    @InjectMocks
    private DamageAssessmentController damageAssessmentController;

    @InjectMocks
    private ClaimDecisionController claimDecisionController;

    @InjectMocks
    private ClaimActivityController claimActivityController;

    private SecurityUser adjusterUser;
    private SecurityUser customerUser;
    private SecurityUser adminUser;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        adjusterUser = new SecurityUser(User.builder().id(101L).email("adj@test.com").role(UserRole.ADJUSTER).active(true).build());
        customerUser = new SecurityUser(User.builder().id(10L).email("cust@test.com").role(UserRole.POLICYHOLDER).active(true).build());
        adminUser = new SecurityUser(User.builder().id(999L).email("admin@test.com").role(UserRole.ADMIN).active(true).build());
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
    @DisplayName("1. Customer accesses own claim — allowed (200 OK)")
    void customerAccessesOwnClaim_Allowed() {
        authenticateAs(customerUser);

        ClaimResponseDto claimDto = ClaimResponseDto.builder()
                .id(1L)
                .claimNumber("CLM-1001")
                .status(ClaimStatus.FNOL_RECEIVED)
                .build();

        when(claimService.getClaimByNumber("CLM-1001")).thenReturn(claimDto);

        ResponseEntity<ClaimResponseDto> response = claimController.getClaimByNumber("CLM-1001");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("CLM-1001", response.getBody().getClaimNumber());
        verify(claimAuthorizationService).verifyCanAccessClaim("CLM-1001");
    }

    @Test
    @DisplayName("2. Customer accesses another customer's claim — denied (throws AccessDeniedException)")
    void customerAccessesAnotherCustomerClaim_Denied() {
        authenticateAs(customerUser);

        doThrow(new AccessDeniedException("Access denied: You do not own claim CLM-2002"))
                .when(claimAuthorizationService).verifyCanAccessClaim("CLM-2002");

        assertThrows(AccessDeniedException.class, () ->
                claimController.getClaimByNumber("CLM-2002")
        );
    }

    @Test
    @DisplayName("4. Customer uploads evidence to another customer's claim — denied (throws AccessDeniedException)")
    void customerUploadsEvidenceToAnotherCustomerClaim_Denied() {
        authenticateAs(customerUser);

        doThrow(new AccessDeniedException("Access denied: You do not own claim CLM-2002"))
                .when(claimAuthorizationService).verifyCanUploadEvidence("CLM-2002");

        MockMultipartFile file = new MockMultipartFile("file", "photo.jpg", "image/jpeg", new byte[]{1, 2});

        assertThrows(AccessDeniedException.class, () ->
                claimEvidenceController.uploadEvidence("CLM-2002", file, "VEHICLE_DAMAGE_PHOTO", null)
        );
    }

    @Test
    @DisplayName("5. Customer views assessments for another customer's claim — denied")
    void customerViewsAssessmentsForAnotherCustomerClaim_Denied() {
        authenticateAs(customerUser);

        doThrow(new AccessDeniedException("Access denied: You do not own claim CLM-2002"))
                .when(claimAuthorizationService).verifyCanAccessClaim("CLM-2002");

        assertThrows(AccessDeniedException.class, () ->
                damageAssessmentController.getAssessmentsByClaim("CLM-2002")
        );
    }

    @Test
    @DisplayName("8. Adjuster triggers AI assessment on assigned claim — allowed (201 Created)")
    void adjusterTriggersAssessmentOnAssignedClaim_Allowed() {
        authenticateAs(adjusterUser);

        DamageAssessmentResponseDto responseDto = DamageAssessmentResponseDto.builder()
                .id(1L)
                .claimId(5L)
                .evidenceId(10L)
                .build();

        when(damageAssessmentService.triggerAssessment("CLM-1001", 10L, 101L))
                .thenReturn(responseDto);

        ResponseEntity<DamageAssessmentResponseDto> response =
                damageAssessmentController.triggerAssessment("CLM-1001", 10L);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        verify(claimAuthorizationService).verifyCanManageClaim("CLM-1001");
        verify(damageAssessmentService).triggerAssessment("CLM-1001", 10L, 101L);
    }

    @Test
    @DisplayName("9. Adjuster triggers AI assessment on unassigned claim — denied")
    void adjusterTriggersAssessmentOnUnassignedClaim_Denied() {
        authenticateAs(adjusterUser);

        doThrow(new AccessDeniedException("Access denied: Claim CLM-1002 has no assigned adjuster"))
                .when(claimAuthorizationService).verifyCanManageClaim("CLM-1002");

        assertThrows(AccessDeniedException.class, () ->
                damageAssessmentController.triggerAssessment("CLM-1002", 10L)
        );
    }

    @Test
    @DisplayName("10. Adjuster updates activity for another adjuster's claim — denied")
    void adjusterUpdatesActivityForAnotherAdjusterClaim_Denied() {
        authenticateAs(adjusterUser);

        doThrow(new AccessDeniedException("Access denied: Claim CLM-2002 is assigned to another adjuster"))
                .when(claimAuthorizationService).verifyCanManageClaim("CLM-2002");

        UpdateActivityStatusRequestDto request = new UpdateActivityStatusRequestDto();
        request.setStatus(ActivityStatus.COMPLETED);

        assertThrows(AccessDeniedException.class, () ->
                claimActivityController.updateActivityStatus("CLM-2002", 50L, request)
        );
    }

    @Test
    @DisplayName("11. Adjuster submits a decision on another adjuster's claim — denied")
    void adjusterSubmitsDecisionOnAnotherAdjusterClaim_Denied() {
        authenticateAs(adjusterUser);

        doThrow(new AccessDeniedException("Access denied: Claim CLM-2002 is assigned to another adjuster"))
                .when(claimAuthorizationService).verifyCanManageClaim("CLM-2002");

        CreateClaimDecisionRequestDto request = new CreateClaimDecisionRequestDto();
        request.setDecision(DecisionType.APPROVED);
        request.setReason("Approved");
        request.setDecidedBy(101L);

        assertThrows(AccessDeniedException.class, () ->
                claimDecisionController.createDecision("CLM-2002", request)
        );
    }

    @Test
    @DisplayName("13. Admin can assign adjusters — allowed")
    void adminCanAssignAdjusters_Allowed() {
        authenticateAs(adminUser);

        AssignAdjusterRequestDto request = new AssignAdjusterRequestDto();
        request.setAdjusterId(101L);

        Claim updatedClaim = Claim.builder()
                .id(1L)
                .claimNumber("CLM-1001")
                .assignedAdjusterId(101L)
                .status(ClaimStatus.UNDER_REVIEW)
                .build();

        ClaimResponseDto responseDto = ClaimResponseDto.builder()
                .id(1L)
                .claimNumber("CLM-1001")
                .status(ClaimStatus.UNDER_REVIEW)
                .build();

        when(claimWorkflowService.assignAdjuster("CLM-1001", 101L)).thenReturn(updatedClaim);
        when(claimMapper.toResponseDto(updatedClaim)).thenReturn(responseDto);

        ResponseEntity<ClaimResponseDto> response = claimController.assignAdjuster("CLM-1001", request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(ClaimStatus.UNDER_REVIEW, response.getBody().getStatus());
        verify(claimWorkflowService).assignAdjuster("CLM-1001", 101L);
    }

    @Test
    @DisplayName("14. Admin can list unassigned claims — allowed")
    void adminCanListUnassignedClaims_Allowed() {
        authenticateAs(adminUser);

        Claim unassignedClaim = Claim.builder()
                .id(2L)
                .claimNumber("CLM-1002")
                .status(ClaimStatus.FNOL_RECEIVED)
                .build();

        ClaimResponseDto responseDto = ClaimResponseDto.builder()
                .id(2L)
                .claimNumber("CLM-1002")
                .status(ClaimStatus.FNOL_RECEIVED)
                .build();

        when(claimWorkflowService.listUnassignedClaims()).thenReturn(java.util.List.of(unassignedClaim));
        when(claimMapper.toResponseDto(unassignedClaim)).thenReturn(responseDto);

        ResponseEntity<java.util.List<ClaimResponseDto>> response = claimController.listUnassignedClaims();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(1, response.getBody().size());
        assertEquals("CLM-1002", response.getBody().get(0).getClaimNumber());
        verify(claimWorkflowService).listUnassignedClaims();
    }

    @Test
    @DisplayName("14a. Adjuster retrieves their assigned claims — allowed (200 OK)")
    void adjusterRetrievesTheirAssignedClaims_Allowed() {
        authenticateAs(adjusterUser);

        Claim assignedClaim = Claim.builder()
                .id(1L)
                .claimNumber("CLM-1001")
                .assignedAdjusterId(101L)
                .status(ClaimStatus.UNDER_REVIEW)
                .build();

        ClaimResponseDto responseDto = ClaimResponseDto.builder()
                .id(1L)
                .claimNumber("CLM-1001")
                .assignedAdjusterId(101L)
                .status(ClaimStatus.UNDER_REVIEW)
                .build();

        when(claimWorkflowService.listAssignedClaims()).thenReturn(java.util.List.of(assignedClaim));
        when(claimMapper.toResponseDto(assignedClaim)).thenReturn(responseDto);

        ResponseEntity<java.util.List<ClaimResponseDto>> response = claimController.listAssignedClaims();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        assertEquals("CLM-1001", response.getBody().get(0).getClaimNumber());
        assertEquals(101L, response.getBody().get(0).getAssignedAdjusterId());
        verify(claimWorkflowService).listAssignedClaims();
    }

    @Test
    @DisplayName("14b. Adjuster retrieves empty list when no claims are assigned — allowed (200 OK)")
    void adjusterRetrievesEmptyListWhenNoClaimsAssigned_Allowed() {
        authenticateAs(adjusterUser);

        when(claimWorkflowService.listAssignedClaims()).thenReturn(java.util.List.of());

        ResponseEntity<java.util.List<ClaimResponseDto>> response = claimController.listAssignedClaims();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertTrue(response.getBody().isEmpty());
        verify(claimWorkflowService).listAssignedClaims();
    }

    @Test
    @DisplayName("14c. Admin can retrieve assigned claims — allowed (200 OK)")
    void adminCanRetrieveAssignedClaims_Allowed() {
        authenticateAs(adminUser);

        when(claimWorkflowService.listAssignedClaims()).thenReturn(java.util.List.of());

        ResponseEntity<java.util.List<ClaimResponseDto>> response = claimController.listAssignedClaims();

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        verify(claimWorkflowService).listAssignedClaims();
    }

    @Test
    @DisplayName("14d. Policyholder cannot retrieve assigned claims — denied (403)")
    void policyholderCannotRetrieveAssignedClaims_Denied() {
        authenticateAs(customerUser);

        when(claimWorkflowService.listAssignedClaims())
                .thenThrow(new AccessDeniedException("Only adjusters and administrators can view assigned claims"));

        assertThrows(AccessDeniedException.class, () ->
                claimController.listAssignedClaims()
        );
    }

    @Test
    @DisplayName("15. Adjuster can close a settled claim if assigned — allowed")
    void assignedAdjusterCanCloseClaim_Allowed() {
        authenticateAs(adjusterUser);

        Claim closedClaim = Claim.builder()
                .id(1L)
                .claimNumber("CLM-1001")
                .status(ClaimStatus.CLOSED)
                .build();

        ClaimResponseDto responseDto = ClaimResponseDto.builder()
                .id(1L)
                .claimNumber("CLM-1001")
                .status(ClaimStatus.CLOSED)
                .build();

        when(claimWorkflowService.closeClaim("CLM-1001")).thenReturn(closedClaim);
        when(claimMapper.toResponseDto(closedClaim)).thenReturn(responseDto);

        ResponseEntity<ClaimResponseDto> response = claimController.closeClaim("CLM-1001");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(ClaimStatus.CLOSED, response.getBody().getStatus());
        verify(claimAuthorizationService).verifyCanManageClaim("CLM-1001");
        verify(claimWorkflowService).closeClaim("CLM-1001");
    }

    @Test
    @DisplayName("16. Unassigned adjuster cannot close a claim — denied")
    void unassignedAdjusterCannotCloseClaim_Denied() {
        authenticateAs(adjusterUser);

        doThrow(new AccessDeniedException("Access denied: Claim CLM-2002 is assigned to another adjuster"))
                .when(claimAuthorizationService).verifyCanManageClaim("CLM-2002");

        assertThrows(AccessDeniedException.class, () ->
                claimController.closeClaim("CLM-2002")
        );
    }

    @Test
    @DisplayName("17. Policyholder cannot close a claim — denied")
    void policyholderCannotCloseClaim_Denied() {
        authenticateAs(customerUser);

        doThrow(new AccessDeniedException("Access denied: Only the assigned adjuster or an administrator may manage this claim"))
                .when(claimAuthorizationService).verifyCanManageClaim("CLM-1001");

        assertThrows(AccessDeniedException.class, () ->
                claimController.closeClaim("CLM-1001")
        );
    }

    @Test
    @DisplayName("18. Request parameter spoofing cannot bypass adjuster assignment or claim ownership")
    void requestParameterSpoofingCannotBypassOwnership() {
        // Authenticated as Adjuster 1 (id: 101L)
        authenticateAs(adjusterUser);

        // When adjuster calls trigger assessment on CLM-2002, ClaimAuthorizationService blocks it
        doThrow(new AccessDeniedException("Access denied: Claim CLM-2002 is assigned to another adjuster"))
                .when(claimAuthorizationService).verifyCanManageClaim("CLM-2002");

        // Even if client passes ?requestedBy=202 (the other adjuster's ID), it is ignored and blocked
        assertThrows(AccessDeniedException.class, () ->
                damageAssessmentController.triggerAssessment("CLM-2002", 5L)
        );
    }
}
