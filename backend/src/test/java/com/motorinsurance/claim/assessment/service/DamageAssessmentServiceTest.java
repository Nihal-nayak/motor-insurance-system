package com.motorinsurance.claim.assessment.service;

import tools.jackson.databind.ObjectMapper;

import com.motorinsurance.claim.assessment.dto.DamageAssessmentResponseDto;
import com.motorinsurance.claim.assessment.entity.DamageAssessment;
import com.motorinsurance.claim.assessment.enums.AssessmentStatus;
import com.motorinsurance.claim.assessment.enums.DamageSeverity;
import com.motorinsurance.claim.assessment.mapper.DamageAssessmentMapper;
import com.motorinsurance.claim.assessment.repository.DamageAssessmentRepository;

import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.evidence.entity.ClaimEvidence;
import com.motorinsurance.claim.evidence.repository.ClaimEvidenceRepository;
import com.motorinsurance.claim.exception.ClaimNotFoundException;
import com.motorinsurance.claim.repository.ClaimRepository;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import com.motorinsurance.user.service.UserService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClient.RequestBodySpec;
import org.springframework.web.client.RestClient.RequestBodyUriSpec;
import org.springframework.web.client.RestClient.ResponseSpec;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for AI damage assessment service.
 * Verifies validation rules, AI service communication, persistence,
 * and error handling.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DamageAssessmentServiceTest {

    @TempDir
    Path tempStorageDir;

    @Mock
    private RestClient aiServiceRestClient;

    @Mock
    private RequestBodyUriSpec requestBodyUriSpec;

    @Mock
    private RequestBodySpec requestBodySpec;

    @Mock
    private ResponseSpec responseSpec;

    @Mock
    private DamageAssessmentRepository damageAssessmentRepository;

    @Mock
    private ClaimRepository claimRepository;

    @Mock
    private ClaimEvidenceRepository claimEvidenceRepository;

    @Mock
    private DamageAssessmentMapper damageAssessmentMapper;

    @Mock
    private UserService userService;

    private ObjectMapper objectMapper;

    private DamageAssessmentService damageAssessmentService;

    private Claim claim;
    private ClaimEvidence evidence;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        damageAssessmentService = new DamageAssessmentService(
                aiServiceRestClient,
                damageAssessmentRepository,
                claimRepository,
                claimEvidenceRepository,
                damageAssessmentMapper,
                objectMapper,
                userService,
                tempStorageDir
        );

        claim = Claim.builder()
                .id(10L)
                .claimNumber("CLM-2026-001")
                .build();

        evidence = ClaimEvidence.builder()
                .id(5L)
                .claimId(10L)
                .storageKey("bumper_damage.jpg")
                .originalFilename("bumper_damage.jpg")
                .contentType("image/jpeg")
                .build();
    }

    @Test
    void shouldThrowWhenClaimNotFound() {
        when(claimRepository.findByClaimNumber("CLM-NON-EXISTENT"))
                .thenReturn(Optional.empty());

        assertThrows(
                ClaimNotFoundException.class,
                () -> damageAssessmentService.triggerAssessment("CLM-NON-EXISTENT", 5L)
        );

        verify(claimEvidenceRepository, never()).findByIdAndClaimId(any(), any());
    }

    @Test
    void shouldThrowWhenEvidenceNotFoundForClaim() {
        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(99L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> damageAssessmentService.triggerAssessment("CLM-2026-001", 99L)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void shouldRejectNonImageEvidence() {
        ClaimEvidence pdfEvidence = ClaimEvidence.builder()
                .id(6L)
                .claimId(10L)
                .storageKey("police_report.pdf")
                .originalFilename("police_report.pdf")
                .contentType("application/pdf")
                .build();

        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(6L, 10L))
                .thenReturn(Optional.of(pdfEvidence));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> damageAssessmentService.triggerAssessment("CLM-2026-001", 6L)
        );

        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void shouldRejectPathTraversalStorageKey() {
        ClaimEvidence maliciousEvidence = ClaimEvidence.builder()
                .id(7L)
                .claimId(10L)
                .storageKey("../etc/passwd")
                .originalFilename("hack.jpg")
                .contentType("image/jpeg")
                .build();

        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(7L, 10L))
                .thenReturn(Optional.of(maliciousEvidence));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> damageAssessmentService.triggerAssessment("CLM-2026-001", 7L)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void shouldThrowWhenPhysicalFileMissing() {
        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(5L, 10L))
                .thenReturn(Optional.of(evidence));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> damageAssessmentService.triggerAssessment("CLM-2026-001", 5L)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void shouldHandleAiServiceUnavailable() throws IOException {
        Path imageFile = tempStorageDir.resolve("bumper_damage.jpg");
        Files.write(imageFile, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});

        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(5L, 10L))
                .thenReturn(Optional.of(evidence));

        when(aiServiceRestClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri("/api/v1/assess-damage")).thenReturn(requestBodySpec);
        when(requestBodySpec.contentType(MediaType.MULTIPART_FORM_DATA)).thenReturn(requestBodySpec);
        when(requestBodySpec.body(any(Object.class))).thenReturn(requestBodySpec);
        when(requestBodySpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(String.class)).thenThrow(new ResourceAccessException("Connection refused"));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> damageAssessmentService.triggerAssessment("CLM-2026-001", 5L)
        );

        assertEquals(HttpStatus.SERVICE_UNAVAILABLE, ex.getStatusCode());
        verify(damageAssessmentRepository, never()).save(any());
    }

    @Test
    void shouldSuccessfullyProcessCompletedAssessment() throws IOException {
        Path imageFile = tempStorageDir.resolve("bumper_damage.jpg");
        Files.write(imageFile, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});

        String mockAiResponse = """
                {
                    "provider": "motor-insurance-ai",
                    "modelName": "vehicle-damage-resnet50",
                    "severity": "MODERATE",
                    "confidence": 0.88,
                    "findings": "Moderate front bumper dent and paint scratches detected.",
                    "detectedComponents": ["front_bumper", "grille"],
                    "assessmentStatus": "COMPLETED",
                    "warnings": []
                }
                """;

        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(5L, 10L))
                .thenReturn(Optional.of(evidence));

        when(aiServiceRestClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri("/api/v1/assess-damage")).thenReturn(requestBodySpec);
        when(requestBodySpec.contentType(MediaType.MULTIPART_FORM_DATA)).thenReturn(requestBodySpec);
        when(requestBodySpec.body(any(Object.class))).thenReturn(requestBodySpec);
        when(requestBodySpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(String.class)).thenReturn(mockAiResponse);

        DamageAssessment savedEntity = DamageAssessment.builder()
                .id(1L)
                .claimId(10L)
                .evidenceId(5L)
                .provider("motor-insurance-ai")
                .modelName("vehicle-damage-resnet50")
                .severity(DamageSeverity.MODERATE)
                .findingsJson(mockAiResponse)
                .confidence(0.88)
                .assessmentStatus(AssessmentStatus.COMPLETED)
                .build();

        DamageAssessmentResponseDto responseDto = DamageAssessmentResponseDto.builder()
                .id(1L)
                .claimId(10L)
                .evidenceId(5L)
                .provider("motor-insurance-ai")
                .modelName("vehicle-damage-resnet50")
                .severity(DamageSeverity.MODERATE)
                .confidence(0.88)
                .assessmentStatus(AssessmentStatus.COMPLETED)
                .findingsJson(mockAiResponse)
                .build();

        when(damageAssessmentRepository.save(any(DamageAssessment.class)))
                .thenReturn(savedEntity);
        when(damageAssessmentMapper.toResponseDto(savedEntity))
                .thenReturn(responseDto);

        DamageAssessmentResponseDto result = damageAssessmentService.triggerAssessment("CLM-2026-001", 5L);

        assertNotNull(result);
        assertEquals(DamageSeverity.MODERATE, result.getSeverity());
        assertEquals(AssessmentStatus.COMPLETED, result.getAssessmentStatus());
        assertEquals(0.88, result.getConfidence());

        ArgumentCaptor<DamageAssessment> captor = ArgumentCaptor.forClass(DamageAssessment.class);
        verify(damageAssessmentRepository).save(captor.capture());
        DamageAssessment captured = captor.getValue();
        assertEquals(10L, captured.getClaimId());
        assertEquals(5L, captured.getEvidenceId());
        assertEquals(DamageSeverity.MODERATE, captured.getSeverity());
        assertEquals(AssessmentStatus.COMPLETED, captured.getAssessmentStatus());
    }

    @Test
    void shouldPersistModelNotConfiguredStatusHonoringBusinessRules() throws IOException {
        Path imageFile = tempStorageDir.resolve("bumper_damage.jpg");
        Files.write(imageFile, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});

        String mockAiResponse = """
                {
                    "provider": "motor-insurance-ai",
                    "modelName": "unconfigured",
                    "severity": "UNKNOWN",
                    "confidence": 0.0,
                    "findings": "Model weights are not configured.",
                    "detectedComponents": [],
                    "assessmentStatus": "MODEL_NOT_CONFIGURED",
                    "warnings": ["Trained model weights missing"]
                }
                """;

        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(5L, 10L))
                .thenReturn(Optional.of(evidence));

        when(aiServiceRestClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri("/api/v1/assess-damage")).thenReturn(requestBodySpec);
        when(requestBodySpec.contentType(MediaType.MULTIPART_FORM_DATA)).thenReturn(requestBodySpec);
        when(requestBodySpec.body(any(Object.class))).thenReturn(requestBodySpec);
        when(requestBodySpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(String.class)).thenReturn(mockAiResponse);

        DamageAssessment savedEntity = DamageAssessment.builder()
                .id(2L)
                .claimId(10L)
                .evidenceId(5L)
                .provider("motor-insurance-ai")
                .modelName("unconfigured")
                .severity(DamageSeverity.UNKNOWN)
                .findingsJson(mockAiResponse)
                .confidence(0.0)
                .assessmentStatus(AssessmentStatus.MODEL_NOT_CONFIGURED)
                .build();

        DamageAssessmentResponseDto responseDto = DamageAssessmentResponseDto.builder()
                .id(2L)
                .claimId(10L)
                .evidenceId(5L)
                .severity(DamageSeverity.UNKNOWN)
                .assessmentStatus(AssessmentStatus.MODEL_NOT_CONFIGURED)
                .build();

        when(damageAssessmentRepository.save(any(DamageAssessment.class)))
                .thenReturn(savedEntity);
        when(damageAssessmentMapper.toResponseDto(savedEntity))
                .thenReturn(responseDto);

        DamageAssessmentResponseDto result = damageAssessmentService.triggerAssessment("CLM-2026-001", 5L);

        assertEquals(AssessmentStatus.MODEL_NOT_CONFIGURED, result.getAssessmentStatus());
        assertEquals(DamageSeverity.UNKNOWN, result.getSeverity());
    }

    @Test
    void shouldGetAssessmentsByClaim() {
        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));

        DamageAssessment assessment = DamageAssessment.builder()
                .id(1L)
                .claimId(10L)
                .build();

        when(damageAssessmentRepository.findByClaimIdOrderByCreatedAtDesc(10L))
                .thenReturn(List.of(assessment));

        DamageAssessmentResponseDto dto = DamageAssessmentResponseDto.builder()
                .id(1L)
                .claimId(10L)
                .build();

        when(damageAssessmentMapper.toResponseDto(assessment)).thenReturn(dto);

        List<DamageAssessmentResponseDto> results = damageAssessmentService.getAssessmentsByClaim("CLM-2026-001");

        assertEquals(1, results.size());
        assertEquals(1L, results.get(0).getId());
    }

    @Test
    void shouldGetSpecificAssessment() {
        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));

        DamageAssessment assessment = DamageAssessment.builder()
                .id(1L)
                .claimId(10L)
                .build();

        when(damageAssessmentRepository.findByIdAndClaimId(1L, 10L))
                .thenReturn(Optional.of(assessment));

        DamageAssessmentResponseDto dto = DamageAssessmentResponseDto.builder()
                .id(1L)
                .claimId(10L)
                .build();

        when(damageAssessmentMapper.toResponseDto(assessment)).thenReturn(dto);

        DamageAssessmentResponseDto result = damageAssessmentService.getAssessment("CLM-2026-001", 1L);

        assertNotNull(result);
        assertEquals(1L, result.getId());
    }

    @Test
    void shouldThrowWhenSpecificAssessmentNotFoundForClaim() {
        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        when(damageAssessmentRepository.findByIdAndClaimId(999L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> damageAssessmentService.getAssessment("CLM-2026-001", 999L)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void shouldThrowWhenEvidenceBelongsToDifferentClaim() {
        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        // Evidence 5L belongs to another claim, so query with claim 10L returns empty
        when(claimEvidenceRepository.findByIdAndClaimId(5L, 10L))
                .thenReturn(Optional.empty());

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> damageAssessmentService.triggerAssessment("CLM-2026-001", 5L)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        assertEquals("Evidence not found for this claim", ex.getReason());
    }

    @Test
    void shouldHandleInvalidJsonResponseFromAiService() throws IOException {
        Path imageFile = tempStorageDir.resolve("bumper_damage.jpg");
        Files.write(imageFile, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});

        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(5L, 10L))
                .thenReturn(Optional.of(evidence));

        when(aiServiceRestClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri("/api/v1/assess-damage")).thenReturn(requestBodySpec);
        when(requestBodySpec.contentType(MediaType.MULTIPART_FORM_DATA)).thenReturn(requestBodySpec);
        when(requestBodySpec.body(any(Object.class))).thenReturn(requestBodySpec);
        when(requestBodySpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(String.class)).thenReturn("This is not valid JSON {[[");

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> damageAssessmentService.triggerAssessment("CLM-2026-001", 5L)
        );

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
        assertEquals("Invalid response from AI service", ex.getReason());
        verify(damageAssessmentRepository, never()).save(any());
    }

    @Test
    void shouldHandleEmptyResponseFromAiService() throws IOException {
        Path imageFile = tempStorageDir.resolve("bumper_damage.jpg");
        Files.write(imageFile, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});

        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(5L, 10L))
                .thenReturn(Optional.of(evidence));

        when(aiServiceRestClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri("/api/v1/assess-damage")).thenReturn(requestBodySpec);
        when(requestBodySpec.contentType(MediaType.MULTIPART_FORM_DATA)).thenReturn(requestBodySpec);
        when(requestBodySpec.body(any(Object.class))).thenReturn(requestBodySpec);
        when(requestBodySpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(String.class)).thenReturn("");

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> damageAssessmentService.triggerAssessment("CLM-2026-001", 5L)
        );

        assertEquals(HttpStatus.BAD_GATEWAY, ex.getStatusCode());
        verify(damageAssessmentRepository, never()).save(any());
    }

    @Test
    void shouldRejectAssessmentTriggeredByUnauthorizedPolicyholder() {
        when(userService.getAuthorizedAssessor(101L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User is not authorized to perform damage assessment. Required role: ADJUSTER or ADMIN. Current role: POLICYHOLDER"
                ));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> damageAssessmentService.triggerAssessment("CLM-2026-001", 5L, 101L)
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(claimRepository, never()).findByClaimNumber(any());
    }

    @Test
    void shouldRejectAssessmentTriggeredByInactiveUser() {
        when(userService.getAuthorizedAssessor(102L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.FORBIDDEN,
                        "User account is inactive with ID: 102"
                ));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> damageAssessmentService.triggerAssessment("CLM-2026-001", 5L, 102L)
        );

        assertEquals(HttpStatus.FORBIDDEN, ex.getStatusCode());
        verify(claimRepository, never()).findByClaimNumber(any());
    }

    @Test
    void shouldRejectAssessmentTriggeredByNonExistentUser() {
        when(userService.getAuthorizedAssessor(999L))
                .thenThrow(new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "User not found with ID: 999"
                ));

        ResponseStatusException ex = assertThrows(
                ResponseStatusException.class,
                () -> damageAssessmentService.triggerAssessment("CLM-2026-001", 5L, 999L)
        );

        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(claimRepository, never()).findByClaimNumber(any());
    }

    @Test
    void shouldAllowAssessmentTriggeredByActiveAdjuster() throws IOException {
        Path imageFile = tempStorageDir.resolve("bumper_damage.jpg");
        Files.write(imageFile, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});

        User adjuster = User.builder()
                .id(20L)
                .email("adj_smith@insurance.com")
                .role(UserRole.ADJUSTER)
                .active(true)
                .build();
        when(userService.getAuthorizedAssessor(20L)).thenReturn(adjuster);

        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(5L, 10L))
                .thenReturn(Optional.of(evidence));

        String mockAiResponse = """
                {
                    "provider": "motor-insurance-ai",
                    "modelName": "cardd-faster-rcnn-resnet50-fpn",
                    "severity": "MODERATE",
                    "confidence": 0.85,
                    "findings": "Front bumper dent detected.",
                    "detectedDamages": [],
                    "assessmentStatus": "COMPLETED"
                }
                """;

        when(aiServiceRestClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri("/api/v1/assess-damage")).thenReturn(requestBodySpec);
        when(requestBodySpec.contentType(MediaType.MULTIPART_FORM_DATA)).thenReturn(requestBodySpec);
        when(requestBodySpec.body(any(Object.class))).thenReturn(requestBodySpec);
        when(requestBodySpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(String.class)).thenReturn(mockAiResponse);

        DamageAssessment savedEntity = DamageAssessment.builder()
                .id(1L)
                .claimId(10L)
                .evidenceId(5L)
                .provider("motor-insurance-ai")
                .modelName("cardd-faster-rcnn-resnet50-fpn")
                .severity(DamageSeverity.MODERATE)
                .confidence(0.85)
                .assessmentStatus(AssessmentStatus.COMPLETED)
                .findingsJson(mockAiResponse)
                .build();

        DamageAssessmentResponseDto responseDto = DamageAssessmentResponseDto.builder()
                .id(1L)
                .claimId(10L)
                .evidenceId(5L)
                .provider("motor-insurance-ai")
                .modelName("cardd-faster-rcnn-resnet50-fpn")
                .severity(DamageSeverity.MODERATE)
                .confidence(0.85)
                .confidenceAvailable(true)
                .assessmentStatus(AssessmentStatus.COMPLETED)
                .build();

        when(damageAssessmentRepository.save(any(DamageAssessment.class))).thenReturn(savedEntity);
        when(damageAssessmentMapper.toResponseDto(savedEntity)).thenReturn(responseDto);

        DamageAssessmentResponseDto result = damageAssessmentService.triggerAssessment("CLM-2026-001", 5L, 20L);

        assertNotNull(result);
        assertEquals(AssessmentStatus.COMPLETED, result.getAssessmentStatus());
        assertEquals(true, result.getConfidenceAvailable());
        verify(userService).getAuthorizedAssessor(20L);
    }

    @Test
    void shouldAllowAssessmentTriggeredByActiveAdmin() throws IOException {
        Path imageFile = tempStorageDir.resolve("bumper_damage.jpg");
        Files.write(imageFile, new byte[]{(byte) 0xFF, (byte) 0xD8, (byte) 0xFF});

        User admin = User.builder()
                .id(1L)
                .email("admin@insurance.com")
                .role(UserRole.ADMIN)
                .active(true)
                .build();
        when(userService.getAuthorizedAssessor(1L)).thenReturn(admin);

        when(claimRepository.findByClaimNumber("CLM-2026-001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(5L, 10L))
                .thenReturn(Optional.of(evidence));

        String mockAiResponse = """
                {
                    "provider": "motor-insurance-ai",
                    "modelName": "cardd-faster-rcnn-resnet50-fpn",
                    "severity": "MODERATE",
                    "confidence": 0.85,
                    "findings": "Front bumper dent detected.",
                    "detectedDamages": [],
                    "assessmentStatus": "COMPLETED"
                }
                """;

        when(aiServiceRestClient.post()).thenReturn(requestBodyUriSpec);
        when(requestBodyUriSpec.uri("/api/v1/assess-damage")).thenReturn(requestBodySpec);
        when(requestBodySpec.contentType(MediaType.MULTIPART_FORM_DATA)).thenReturn(requestBodySpec);
        when(requestBodySpec.body(any(Object.class))).thenReturn(requestBodySpec);
        when(requestBodySpec.retrieve()).thenReturn(responseSpec);
        when(responseSpec.body(String.class)).thenReturn(mockAiResponse);

        DamageAssessment savedEntity = DamageAssessment.builder()
                .id(2L)
                .claimId(10L)
                .evidenceId(5L)
                .severity(DamageSeverity.MODERATE)
                .confidence(0.85)
                .assessmentStatus(AssessmentStatus.COMPLETED)
                .findingsJson(mockAiResponse)
                .build();

        DamageAssessmentResponseDto responseDto = DamageAssessmentResponseDto.builder()
                .id(2L)
                .claimId(10L)
                .evidenceId(5L)
                .severity(DamageSeverity.MODERATE)
                .confidence(0.85)
                .confidenceAvailable(true)
                .assessmentStatus(AssessmentStatus.COMPLETED)
                .build();

        when(damageAssessmentRepository.save(any(DamageAssessment.class))).thenReturn(savedEntity);
        when(damageAssessmentMapper.toResponseDto(savedEntity)).thenReturn(responseDto);

        DamageAssessmentResponseDto result = damageAssessmentService.triggerAssessment("CLM-2026-001", 5L, 1L);

        assertNotNull(result);
        assertEquals(AssessmentStatus.COMPLETED, result.getAssessmentStatus());
        verify(userService).getAuthorizedAssessor(1L);
    }
}
