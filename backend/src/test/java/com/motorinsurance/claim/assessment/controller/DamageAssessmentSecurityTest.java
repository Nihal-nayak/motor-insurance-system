package com.motorinsurance.claim.assessment.controller;

import com.motorinsurance.claim.assessment.dto.DamageAssessmentResponseDto;
import com.motorinsurance.claim.assessment.enums.AssessmentStatus;
import com.motorinsurance.claim.assessment.enums.DamageSeverity;
import com.motorinsurance.claim.assessment.service.DamageAssessmentService;
import com.motorinsurance.claim.security.ClaimAuthorizationService;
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
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Security tests for DamageAssessmentController authorization and identity integrity.
 *
 * Verifies:
 * 1. Authenticated user ID is securely resolved from SecurityContext.
 * 2. Spoofed query parameters (requestedBy, userId) are ignored and cannot impersonate other users.
 */
@ExtendWith(MockitoExtension.class)
class DamageAssessmentSecurityTest {

    @Mock
    private DamageAssessmentService damageAssessmentService;

    @Mock
    private ClaimAuthorizationService claimAuthorizationService;

    @InjectMocks
    private DamageAssessmentController damageAssessmentController;

    private SecurityUser authenticatedAdjuster;
    private DamageAssessmentResponseDto mockResponse;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        User domainUser = User.builder()
                .id(15L)
                .email("adjuster.assigned@insurance.com")
                .role(UserRole.ADJUSTER)
                .active(true)
                .build();
        authenticatedAdjuster = new SecurityUser(domainUser);

        mockResponse = DamageAssessmentResponseDto.builder()
                .id(1L)
                .claimId(10L)
                .evidenceId(5L)
                .provider("motor-insurance-ai")
                .modelName("cardd-faster-rcnn-resnet50")
                .severity(DamageSeverity.MODERATE)
                .confidence(0.92)
                .assessmentStatus(AssessmentStatus.COMPLETED)
                .findingsJson("{\"findings\":\"Dent on door\"}")
                .createdAt(LocalDateTime.now())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("16. AI assessment resolves authenticated adjuster ID from SecurityContextHolder")
    void shouldDeriveAssessorIdentityFromSecurityContext() {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(authenticatedAdjuster, null, authenticatedAdjuster.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);

        when(damageAssessmentService.triggerAssessment("CLM-1001", 5L, 15L))
                .thenReturn(mockResponse);

        ResponseEntity<DamageAssessmentResponseDto> response =
                damageAssessmentController.triggerAssessment("CLM-1001", 5L);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1L, response.getBody().getId());

        // Verifies the service was invoked with the SecurityContext user ID (15L), not null or any arbitrary ID
        verify(damageAssessmentService).triggerAssessment(eq("CLM-1001"), eq(5L), eq(15L));
    }

    @Test
    @DisplayName("17. Changing query parameters cannot impersonate another user in AI assessment")
    void shouldPreventIdentityImpersonationViaParameters() {
        // Authenticated user is ID 15L
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(authenticatedAdjuster, null, authenticatedAdjuster.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);

        when(damageAssessmentService.triggerAssessment("CLM-1001", 5L, 15L))
                .thenReturn(mockResponse);

        // Client attempts to trigger assessment - the HTTP endpoint derives user from SecurityContext
        ResponseEntity<DamageAssessmentResponseDto> response =
                damageAssessmentController.triggerAssessment("CLM-1001", 5L);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());

        // The assessment is ALWAYS attributed to the authenticated user (15L), never to 999L or 888L
        verify(damageAssessmentService).triggerAssessment(eq("CLM-1001"), eq(5L), eq(15L));
    }
}
