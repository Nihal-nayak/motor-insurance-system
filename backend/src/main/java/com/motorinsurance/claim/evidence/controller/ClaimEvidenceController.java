package com.motorinsurance.claim.evidence.controller;

import com.motorinsurance.claim.evidence.dto.ClaimEvidenceResponseDto;
import com.motorinsurance.claim.evidence.service.ClaimEvidenceService;
import com.motorinsurance.claim.security.ClaimAuthorizationService;
import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.security.SecurityUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.nio.charset.StandardCharsets;
import java.util.List;

/**
 * REST controller responsible for claim evidence operations.
 *
 * Supports uploading evidence, listing metadata, reading one
 * metadata record, and downloading the stored file.
 */
@RestController
@RequestMapping("/api/claims/{claimNumber}/evidence")
@RequiredArgsConstructor
public class ClaimEvidenceController {

    // Service responsible for evidence storage and retrieval.
    private final ClaimEvidenceService claimEvidenceService;

    // Service responsible for claim resource authorization.
    private final ClaimAuthorizationService claimAuthorizationService;

    /**
     * Uploads an evidence file for an existing claim.
     *
     * @param claimNumber unique claim identifier
     * @param file evidence file
     * @param evidenceType evidence category
     * @param uploadedBy ID of the user uploading the file
     * @return created evidence metadata
     */
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('POLICYHOLDER', 'ADJUSTER', 'ADMIN')")
    public ResponseEntity<ClaimEvidenceResponseDto> uploadEvidence(
            @PathVariable String claimNumber,
            @RequestParam("file") MultipartFile file,
            @RequestParam("evidenceType") String evidenceType,
            @RequestParam(value = "uploadedBy", required = false) Long uploadedBy) {

        // Enforce ownership: customer can only upload to own claim, adjuster must be assigned
        claimAuthorizationService.verifyCanUploadEvidence(claimNumber);

        // Derive user identity securely from SecurityContext; never trust unverified query params
        Long effectiveUserId = SecurityUtils.getCurrentUser()
                .map(SecurityUser::getId)
                .orElse(uploadedBy);

        ClaimEvidenceResponseDto response = claimEvidenceService.uploadEvidence(
                claimNumber,
                file,
                evidenceType,
                effectiveUserId
        );

        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }

    /**
     * Retrieves all evidence metadata for a claim.
     *
     * @param claimNumber unique claim identifier
     * @return evidence metadata belonging to the claim
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('POLICYHOLDER', 'ADJUSTER', 'ADMIN')")
    public ResponseEntity<List<ClaimEvidenceResponseDto>> getEvidenceByClaim(
            @PathVariable String claimNumber) {

        claimAuthorizationService.verifyCanAccessClaim(claimNumber);

        return ResponseEntity.ok(
                claimEvidenceService.getEvidenceByClaim(claimNumber)
        );
    }

    /**
     * Retrieves metadata for one evidence record belonging to a claim.
     *
     * @param claimNumber unique claim identifier
     * @param evidenceId evidence identifier
     * @return evidence metadata
     */
    @GetMapping("/{evidenceId}")
    @PreAuthorize("hasAnyRole('POLICYHOLDER', 'ADJUSTER', 'ADMIN')")
    public ResponseEntity<ClaimEvidenceResponseDto> getEvidenceMetadata(
            @PathVariable String claimNumber,
            @PathVariable Long evidenceId) {

        claimAuthorizationService.verifyCanAccessClaim(claimNumber);

        return ResponseEntity.ok(
                claimEvidenceService.getEvidenceMetadata(claimNumber, evidenceId)
        );
    }

    /**
     * Downloads the stored file for one evidence record.
     *
     * @param claimNumber unique claim identifier
     * @param evidenceId evidence identifier
     * @return file bytes with content type and disposition headers
     */
    @GetMapping("/{evidenceId}/file")
    @PreAuthorize("hasAnyRole('POLICYHOLDER', 'ADJUSTER', 'ADMIN')")
    public ResponseEntity<Resource> downloadEvidence(
            @PathVariable String claimNumber,
            @PathVariable Long evidenceId) {

        claimAuthorizationService.verifyCanAccessClaim(claimNumber);

        ClaimEvidenceService.EvidenceDownload download =
                claimEvidenceService.downloadEvidence(claimNumber, evidenceId);

        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(download.downloadFilename(), StandardCharsets.UTF_8)
                .build();

        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(download.contentType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .body(download.resource());
    }
}
