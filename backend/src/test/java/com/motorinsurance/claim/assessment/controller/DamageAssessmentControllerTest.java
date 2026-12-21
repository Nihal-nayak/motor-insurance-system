package com.motorinsurance.claim.assessment.controller;

import com.motorinsurance.claim.assessment.dto.DamageAssessmentResponseDto;
import com.motorinsurance.claim.assessment.enums.AssessmentStatus;
import com.motorinsurance.claim.assessment.enums.DamageSeverity;
import com.motorinsurance.claim.assessment.service.DamageAssessmentService;
import com.motorinsurance.claim.security.ClaimAuthorizationService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for DamageAssessmentController.
 */
@ExtendWith(MockitoExtension.class)
class DamageAssessmentControllerTest {

    @Mock
    private DamageAssessmentService damageAssessmentService;

    @Mock
    private ClaimAuthorizationService claimAuthorizationService;

    @InjectMocks
    private DamageAssessmentController damageAssessmentController;

    private DamageAssessmentResponseDto responseDto;

    @BeforeEach
    void setUp() {
        responseDto = DamageAssessmentResponseDto.builder()
                .id(1L)
                .claimId(10L)
                .evidenceId(5L)
                .provider("motor-insurance-ai")
                .modelName("vehicle-damage-resnet50")
                .severity(DamageSeverity.MODERATE)
                .confidence(0.85)
                .assessmentStatus(AssessmentStatus.COMPLETED)
                .findingsJson("{\"findings\":\"Dent on front bumper\"}")
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    void shouldTriggerAssessmentAndReturnCreatedStatus() {
        when(damageAssessmentService.triggerAssessment("CLM-1001", 5L, null))
                .thenReturn(responseDto);

        ResponseEntity<DamageAssessmentResponseDto> response =
                damageAssessmentController.triggerAssessment("CLM-1001", 5L);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1L, response.getBody().getId());
        assertEquals(DamageSeverity.MODERATE, response.getBody().getSeverity());
        verify(damageAssessmentService).triggerAssessment("CLM-1001", 5L, null);
    }

    @Test
    void shouldTriggerAssessmentWithRequestedBy() {
        when(damageAssessmentService.triggerAssessment("CLM-1001", 5L, 20L))
                .thenReturn(responseDto);

        ResponseEntity<DamageAssessmentResponseDto> response =
                damageAssessmentController.triggerAssessment("CLM-1001", 5L, 20L);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1L, response.getBody().getId());
        verify(damageAssessmentService).triggerAssessment("CLM-1001", 5L, 20L);
    }

    @Test
    void shouldGetAssessmentsByClaim() {
        when(damageAssessmentService.getAssessmentsByClaim("CLM-1001"))
                .thenReturn(List.of(responseDto));

        ResponseEntity<List<DamageAssessmentResponseDto>> response =
                damageAssessmentController.getAssessmentsByClaim("CLM-1001");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1, response.getBody().size());
        verify(damageAssessmentService).getAssessmentsByClaim("CLM-1001");
    }

    @Test
    void shouldGetSingleAssessment() {
        when(damageAssessmentService.getAssessment("CLM-1001", 1L))
                .thenReturn(responseDto);

        ResponseEntity<DamageAssessmentResponseDto> response =
                damageAssessmentController.getAssessment("CLM-1001", 1L);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(1L, response.getBody().getId());
        verify(damageAssessmentService).getAssessment("CLM-1001", 1L);
    }
}
