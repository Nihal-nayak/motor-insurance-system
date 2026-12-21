package com.motorinsurance.claim.evidence.dto;

import com.motorinsurance.claim.evidence.enums.EvidenceType;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/**
 * Response DTO containing claim evidence metadata.
 *
 * The physical storage location is intentionally omitted so
 * clients never receive an internal filesystem path.
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ClaimEvidenceResponseDto {

    // Unique identifier of the evidence record.
    private Long id;

    // Claim to which this evidence belongs.
    private Long claimId;

    // User who uploaded the file.
    private Long uploadedBy;

    // Sanitized original filename supplied by the client.
    private String originalFilename;

    // Category of evidence.
    private EvidenceType evidenceType;

    // Detected content type, such as image/jpeg or application/pdf.
    private String contentType;

    // SHA-256 hex digest of the file contents.
    private String contentHash;

    // Timestamp when the evidence was recorded.
    private LocalDateTime uploadedAt;
}
