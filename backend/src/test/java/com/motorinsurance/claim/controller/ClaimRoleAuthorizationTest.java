package com.motorinsurance.claim.controller;

import com.motorinsurance.claim.evidence.controller.ClaimEvidenceController;
import com.motorinsurance.claim.evidence.dto.ClaimEvidenceResponseDto;
import com.motorinsurance.claim.evidence.enums.EvidenceType;
import com.motorinsurance.claim.evidence.service.ClaimEvidenceService;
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
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests role-based access control and identity preservation on claim evidence endpoints.
 */
@ExtendWith(MockitoExtension.class)
class ClaimRoleAuthorizationTest {

    @Mock
    private ClaimEvidenceService claimEvidenceService;

    @Mock
    private ClaimAuthorizationService claimAuthorizationService;

    @InjectMocks
    private ClaimEvidenceController claimEvidenceController;

    private SecurityUser policyholderUser;
    private MockMultipartFile sampleFile;
    private ClaimEvidenceResponseDto sampleEvidenceResponse;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        User user = User.builder()
                .id(25L)
                .email("policyholder@gmail.com")
                .role(UserRole.POLICYHOLDER)
                .active(true)
                .build();
        policyholderUser = new SecurityUser(user);

        sampleFile = new MockMultipartFile("file", "photo.jpg", "image/jpeg", new byte[]{1, 2, 3});

        sampleEvidenceResponse = ClaimEvidenceResponseDto.builder()
                .id(101L)
                .claimId(5L)
                .evidenceType(EvidenceType.VEHICLE_DAMAGE_PHOTO)
                .originalFilename("photo.jpg")
                .contentType("image/jpeg")
                .contentHash("abc123hash")
                .uploadedBy(25L)
                .uploadedAt(LocalDateTime.now())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("13 & 17. Evidence upload derives uploadedBy from SecurityContext, preventing parameter spoofing")
    void shouldDeriveUploadedByFromSecurityContextAndIgnoreSpoofedParam() {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(policyholderUser, null, policyholderUser.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);

        when(claimEvidenceService.uploadEvidence(eq("CLM-1001"), eq(sampleFile), eq("VEHICLE_DAMAGE_PHOTO"), eq(25L)))
                .thenReturn(sampleEvidenceResponse);

        // Client attempts to pass a spoofed uploadedBy query parameter of 9999L
        ResponseEntity<ClaimEvidenceResponseDto> response = claimEvidenceController.uploadEvidence(
                "CLM-1001",
                sampleFile,
                "VEHICLE_DAMAGE_PHOTO",
                9999L
        );

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());

        // Verifies the service was invoked with the real authenticated user ID (25L), NOT 9999L
        verify(claimEvidenceService).uploadEvidence(eq("CLM-1001"), eq(sampleFile), eq("VEHICLE_DAMAGE_PHOTO"), eq(25L));
    }
}
