package com.motorinsurance.claim.assessment.service;

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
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
import com.motorinsurance.user.service.UserService;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

/**
 * Service responsible for triggering AI damage assessments
 * and persisting the results in the database.
 *
 * This service coordinates between the existing evidence storage,
 * the external Python AI service, and the damage_assessments table.
 *
 * The AI assessment is advisory only. It does not modify claim
 * status or make any automated claim decisions.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class DamageAssessmentService {

    // RestClient configured with the AI service base URL and timeouts.
    private final RestClient aiServiceRestClient;

    // Repository for persisting damage assessment records.
    private final DamageAssessmentRepository damageAssessmentRepository;

    // Repository used to verify that a claim exists.
    private final ClaimRepository claimRepository;

    // Repository used to verify evidence ownership.
    private final ClaimEvidenceRepository claimEvidenceRepository;

    // Mapper converts assessment entities into response DTOs.
    private final DamageAssessmentMapper damageAssessmentMapper;

    // Jackson ObjectMapper for JSON serialization of AI findings.
    private final ObjectMapper objectMapper;

    // Service used to validate the authorized assessor.
    private final UserService userService;

    // Absolute directory where evidence files are stored on disk.
    private final Path evidenceStorageDirectory;

    /**
     * Triggers an AI damage assessment for a specific evidence file.
     * Backwards-compatible overload without user authorization check.
     *
     * @param claimNumber unique claim identifier
     * @param evidenceId evidence file to assess
     * @return saved damage assessment response
     */
    @Transactional
    public DamageAssessmentResponseDto triggerAssessment(
            String claimNumber,
            Long evidenceId) {
        return triggerAssessment(claimNumber, evidenceId, null);
    }

    /**
     * Triggers an AI damage assessment for a specific evidence file with authorization check.
     *
     * Steps:
     * 1. Validate authorization of the requesting user (if provided).
     * 2. Verify the claim exists.
     * 3. Verify the evidence belongs to the claim.
     * 4. Read the evidence file from disk.
     * 5. Send the image to the Python AI service.
     * 6. Parse the AI response.
     * 7. Persist the assessment in the database.
     * 8. Return the assessment as a response DTO.
     *
     * @param claimNumber unique claim identifier
     * @param evidenceId evidence file to assess
     * @param requestedBy ID of the user requesting the assessment (optional)
     * @return saved damage assessment response
     */
    @Transactional
    public DamageAssessmentResponseDto triggerAssessment(
            String claimNumber,
            Long evidenceId,
            Long requestedBy) {

        // Step 1: Validate authorization if requestedBy is specified.
        if (requestedBy != null) {
            userService.getAuthorizedAssessor(requestedBy);
        }

        // Step 2: Find the claim using its unique claim number.
        Claim claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() -> new ClaimNotFoundException(claimNumber));

        // Step 3: Find the evidence and verify it belongs to this claim.
        ClaimEvidence evidence = claimEvidenceRepository
                .findByIdAndClaimId(evidenceId, claim.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Evidence not found for this claim"
                ));

        // Step 4: Verify the evidence file content type is an image.
        String contentType = evidence.getContentType();
        if (!isImageContentType(contentType)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Evidence file is not an image. "
                            + "AI damage assessment requires JPEG or PNG images. "
                            + "Content type: " + contentType
            );
        }

        // Step 5: Read the physical evidence file from disk.
        Path filePath = resolveEvidenceFile(evidence.getStorageKey());

        // Step 6: Send the image to the Python AI service.
        String aiResponseJson = callAiService(filePath, contentType);

        // Step 7: Parse and validate the AI response.
        DamageAssessment assessment = parseAndBuildAssessment(
                aiResponseJson, claim.getId(), evidenceId
        );

        // Step 8: Persist the assessment.
        DamageAssessment saved = damageAssessmentRepository.save(assessment);
        log.info(
                "Damage assessment saved: id={}, claim={}, severity={}, status={}",
                saved.getId(), claimNumber, saved.getSeverity(), saved.getAssessmentStatus()
        );

        return damageAssessmentMapper.toResponseDto(saved);
    }

    /**
     * Retrieves all damage assessments for a claim.
     *
     * @param claimNumber unique claim identifier
     * @return assessments belonging to the claim, newest first
     */
    @Transactional(readOnly = true)
    public List<DamageAssessmentResponseDto> getAssessmentsByClaim(
            String claimNumber) {

        Claim claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() -> new ClaimNotFoundException(claimNumber));

        return damageAssessmentRepository
                .findByClaimIdOrderByCreatedAtDesc(claim.getId())
                .stream()
                .map(damageAssessmentMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves one damage assessment by its ID, verified against the claim.
     *
     * @param claimNumber unique claim identifier
     * @param assessmentId assessment identifier
     * @return assessment response DTO
     */
    @Transactional(readOnly = true)
    public DamageAssessmentResponseDto getAssessment(
            String claimNumber,
            Long assessmentId) {

        Claim claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() -> new ClaimNotFoundException(claimNumber));

        DamageAssessment assessment = damageAssessmentRepository
                .findByIdAndClaimId(assessmentId, claim.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Assessment not found for this claim"
                ));

        return damageAssessmentMapper.toResponseDto(assessment);
    }

    /**
     * Checks whether the content type represents an image
     * suitable for AI damage assessment.
     */
    private boolean isImageContentType(String contentType) {
        return "image/jpeg".equals(contentType)
                || "image/png".equals(contentType);
    }

    /**
     * Resolves the evidence file path within the storage directory.
     * Includes path traversal prevention.
     */
    private Path resolveEvidenceFile(String storageKey) {
        if (storageKey == null
                || storageKey.isBlank()
                || storageKey.contains("..")
                || storageKey.contains("/")
                || storageKey.contains("\\")) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Evidence file not found"
            );
        }

        Path root = evidenceStorageDirectory.toAbsolutePath().normalize();
        Path resolved = root.resolve(storageKey).normalize();

        if (!resolved.startsWith(root)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Evidence file not found"
            );
        }

        if (!Files.isRegularFile(resolved)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Evidence file not found on disk"
            );
        }

        return resolved;
    }

    /**
     * Sends the evidence image to the Python AI service via
     * HTTP multipart/form-data POST and returns the raw JSON response.
     *
     * @param filePath path to the evidence image on disk
     * @param contentType MIME type of the evidence file
     * @return raw JSON response from the AI service
     */
    private String callAiService(Path filePath, String contentType) {
        try {
            // Build multipart request body using standard Spring Web MultiValueMap.
            // This avoids any reactive-streams dependency.
            MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
            body.add("file", new FileSystemResource(filePath));

            // Send the request to the AI service.
            String responseBody = aiServiceRestClient
                    .post()
                    .uri("/api/v1/assess-damage")
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            if (responseBody == null || responseBody.isBlank()) {
                throw new ResponseStatusException(
                        HttpStatus.BAD_GATEWAY,
                        "AI service returned an empty response"
                );
            }

            return responseBody;

        } catch (ResourceAccessException exception) {
            // The Python AI service is not reachable.
            log.error(
                    "AI service is unavailable: {}",
                    exception.getMessage()
            );
            throw new ResponseStatusException(
                    HttpStatus.SERVICE_UNAVAILABLE,
                    "AI damage assessment service is currently unavailable. "
                            + "Please try again later.",
                    exception
            );
        } catch (ResponseStatusException exception) {
            // Re-throw our own exceptions.
            throw exception;
        } catch (Exception exception) {
            log.error(
                    "Failed to communicate with AI service: {}",
                    exception.getMessage(),
                    exception
            );
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Failed to communicate with the AI service",
                    exception
            );
        }
    }

    /**
     * Parses the AI service JSON response and builds a
     * DamageAssessment entity ready for database persistence.
     *
     * @param aiResponseJson raw JSON from the AI service
     * @param claimId ID of the claim
     * @param evidenceId ID of the evidence file
     * @return DamageAssessment entity (not yet saved)
     */
    private DamageAssessment parseAndBuildAssessment(
            String aiResponseJson,
            Long claimId,
            Long evidenceId) {

        try {
            JsonNode root = objectMapper.readTree(aiResponseJson);

            // Extract fields from the AI response.
            String provider = getTextOrDefault(root, "provider", "unknown");
            String modelName = getTextOrDefault(root, "modelName", "unknown");
            String severityStr = getTextOrDefault(root, "severity", "UNKNOWN");
            double confidence = root.has("confidence")
                    ? root.get("confidence").asDouble(0.0)
                    : 0.0;
            String statusStr = getTextOrDefault(
                    root, "assessmentStatus", "PROCESSING_FAILED"
            );

            // Parse severity safely.
            DamageSeverity severity;
            try {
                severity = DamageSeverity.valueOf(severityStr);
            } catch (IllegalArgumentException e) {
                severity = DamageSeverity.UNKNOWN;
            }

            // Parse assessment status safely.
            AssessmentStatus status;
            try {
                status = AssessmentStatus.valueOf(statusStr);
            } catch (IllegalArgumentException e) {
                status = AssessmentStatus.PROCESSING_FAILED;
            }

            // Distinguish missing/unconfigured confidence from actual inference confidence:
            // Placeholder/zero confidence is enforced for non-completed or unconfigured assessments.
            if (status != AssessmentStatus.COMPLETED) {
                confidence = 0.0;
            }

            BigDecimal confidenceDecimal = BigDecimal.valueOf(confidence).setScale(4, RoundingMode.HALF_UP);

            return DamageAssessment.builder()
                    .claimId(claimId)
                    .evidenceId(evidenceId)
                    .provider(provider)
                    .modelName(modelName)
                    .severity(severity)
                    .findingsJson(aiResponseJson)
                    .confidence(confidenceDecimal)
                    .assessmentStatus(status)
                    .build();

        } catch (JacksonException exception) {
            // JacksonException is the base exception in Jackson 3.
            // JsonProcessingException no longer exists as a separate class.
            log.error(
                    "Failed to parse AI response: {}",
                    exception.getMessage()
            );
            throw new ResponseStatusException(
                    HttpStatus.BAD_GATEWAY,
                    "Invalid response from AI service",
                    exception
            );
        }
    }

    /**
     * Safely extracts a text value from a JSON node,
     * returning a default if the field is missing or null.
     */
    private String getTextOrDefault(
            JsonNode node, String field, String defaultValue) {
        return node.has(field) && !node.get(field).isNull()
                ? node.get(field).asText(defaultValue)
                : defaultValue;
    }
}
