package com.motorinsurance.claim.evidence.service;

import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.evidence.dto.ClaimEvidenceResponseDto;
import com.motorinsurance.claim.evidence.entity.ClaimEvidence;
import com.motorinsurance.claim.evidence.enums.EvidenceType;
import com.motorinsurance.claim.evidence.mapper.ClaimEvidenceMapper;
import com.motorinsurance.claim.evidence.repository.ClaimEvidenceRepository;
import com.motorinsurance.claim.exception.ClaimNotFoundException;
import com.motorinsurance.claim.repository.ClaimRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * Service responsible for storing and retrieving claim evidence.
 *
 * File bytes are written under the configured storage directory.
 * Only metadata is persisted in the claim_evidence table.
 */
@Service
@RequiredArgsConstructor
public class ClaimEvidenceService {

    // Maximum accepted upload size: 10 MB.
    private static final long MAX_FILE_SIZE_BYTES = 10L * 1024 * 1024;

    private static final byte[] JPEG_SIGNATURE = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF
    };

    private static final byte[] PNG_SIGNATURE = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A
    };

    private static final byte[] PDF_SIGNATURE = {
            0x25, 0x50, 0x44, 0x46
    };

    // Repository used to persist evidence metadata.
    private final ClaimEvidenceRepository claimEvidenceRepository;

    // Repository used to verify that a claim exists.
    private final ClaimRepository claimRepository;

    // Mapper converts evidence entities into response DTOs.
    private final ClaimEvidenceMapper claimEvidenceMapper;

    // Absolute directory created from app.file-storage.location.
    private final Path evidenceStorageDirectory;

    /**
     * Stores an evidence file for an existing claim and records its metadata.
     *
     * @param claimNumber unique claim identifier
     * @param file uploaded file
     * @param evidenceType requested evidence category
     * @param uploadedBy ID of the user uploading the file
     * @return saved evidence metadata
     */
    @Transactional
    public ClaimEvidenceResponseDto uploadEvidence(
            String claimNumber,
            MultipartFile file,
            String evidenceType,
            Long uploadedBy) {

        // Step 1: Reject an empty upload before any other work.
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Evidence file must not be empty"
            );
        }

        // Step 2: Enforce the 10 MB limit in application code.
        if (file.getSize() > MAX_FILE_SIZE_BYTES) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Evidence file must not exceed 10 MB"
            );
        }

        // Step 3: Require a positive uploader id. Authentication is not
        // wired yet, so the caller supplies the user id directly.
        if (uploadedBy == null || uploadedBy <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "uploadedBy must be a positive user ID"
            );
        }

        // Step 4: Accept only known evidence categories.
        EvidenceType parsedType = parseEvidenceType(evidenceType);

        // Step 5: Find the claim using its unique claim number.
        Claim claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() -> new ClaimNotFoundException(claimNumber));

        byte[] content = readContent(file);

        if (content.length == 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Evidence file must not be empty"
            );
        }

        if (content.length > MAX_FILE_SIZE_BYTES) {
            throw new ResponseStatusException(
                    HttpStatus.PAYLOAD_TOO_LARGE,
                    "Evidence file must not exceed 10 MB"
            );
        }

        // Step 6: Detect the type from the file signature.
        DetectedFile detectedFile = detectFile(content);

        // Step 7: Hash the bytes and write them under a generated name.
        String contentHash = sha256(content);
        String storageKey = UUID.randomUUID() + detectedFile.extension();
        Path storedFile = resolveStoragePath(storageKey);

        try {
            Files.write(storedFile, content);
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "Unable to store the evidence file",
                    exception
            );
        }

        // Step 8: Persist metadata. Remove the file if the database save fails.
        try {
            ClaimEvidence evidence = ClaimEvidence.builder()
                    .claimId(claim.getId())
                    .uploadedBy(uploadedBy)
                    .storageKey(storageKey)
                    .originalFilename(sanitizeFilename(file.getOriginalFilename()))
                    .evidenceType(parsedType)
                    .contentType(detectedFile.contentType())
                    .contentHash(contentHash)
                    .build();

            ClaimEvidence savedEvidence = claimEvidenceRepository.save(evidence);
            return claimEvidenceMapper.toResponseDto(savedEvidence);
        } catch (RuntimeException exception) {
            deleteQuietly(storedFile);
            throw exception;
        }
    }

    /**
     * Retrieves all evidence metadata for a claim.
     *
     * @param claimNumber unique claim identifier
     * @return evidence metadata belonging to the claim
     */
    @Transactional(readOnly = true)
    public List<ClaimEvidenceResponseDto> getEvidenceByClaim(String claimNumber) {
        Claim claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() -> new ClaimNotFoundException(claimNumber));

        return claimEvidenceRepository.findByClaimId(claim.getId())
                .stream()
                .map(claimEvidenceMapper::toResponseDto)
                .toList();
    }

    /**
     * Retrieves one evidence record that belongs to the requested claim.
     *
     * @param claimNumber unique claim identifier
     * @param evidenceId evidence identifier
     * @return evidence metadata
     */
    @Transactional(readOnly = true)
    public ClaimEvidenceResponseDto getEvidenceMetadata(
            String claimNumber,
            Long evidenceId) {

        ClaimEvidence evidence = findEvidenceForClaim(claimNumber, evidenceId);
        return claimEvidenceMapper.toResponseDto(evidence);
    }

    /**
     * Opens the stored file for a claim's evidence record.
     *
     * @param claimNumber unique claim identifier
     * @param evidenceId evidence identifier
     * @return downloadable file resource and response headers data
     */
    @Transactional(readOnly = true)
    public EvidenceDownload downloadEvidence(String claimNumber, Long evidenceId) {
        ClaimEvidence evidence = findEvidenceForClaim(claimNumber, evidenceId);
        Path storedFile = resolveStoragePath(evidence.getStorageKey());

        if (!Files.isRegularFile(storedFile)) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Evidence file not found"
            );
        }

        Resource resource = new FileSystemResource(storedFile);
        return new EvidenceDownload(
                resource,
                evidence.getContentType(),
                evidence.getOriginalFilename()
        );
    }

    /**
     * Loads evidence only when it belongs to the claim identified
     * by the supplied claim number.
     */
    private ClaimEvidence findEvidenceForClaim(String claimNumber, Long evidenceId) {
        Claim claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() -> new ClaimNotFoundException(claimNumber));

        return claimEvidenceRepository.findByIdAndClaimId(evidenceId, claim.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Evidence not found"
                ));
    }

    /**
     * Converts the submitted evidence type into the application enum.
     */
    private EvidenceType parseEvidenceType(String evidenceType) {
        if (evidenceType == null || evidenceType.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Evidence type is required"
            );
        }

        try {
            return EvidenceType.valueOf(evidenceType.trim());
        } catch (IllegalArgumentException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid evidence type"
            );
        }
    }

    /**
     * Reads the upload into memory after the size check.
     */
    private byte[] readContent(MultipartFile file) {
        try {
            return file.getBytes();
        } catch (IOException exception) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Unable to read the uploaded file",
                    exception
            );
        }
    }

    /**
     * Identifies JPEG, PNG, or PDF content from the leading file bytes.
     */
    private DetectedFile detectFile(byte[] content) {
        if (startsWith(content, JPEG_SIGNATURE)) {
            return new DetectedFile("image/jpeg", ".jpg");
        }

        if (startsWith(content, PNG_SIGNATURE)) {
            return new DetectedFile("image/png", ".png");
        }

        if (startsWith(content, PDF_SIGNATURE)) {
            return new DetectedFile("application/pdf", ".pdf");
        }

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Unsupported file type. Only JPEG, PNG and PDF files are allowed"
        );
    }

    /**
     * Resolves a generated storage key inside the configured directory.
     *
     * Client paths are never accepted. Keys that contain separators
     * or parent-directory segments are rejected.
     */
    private Path resolveStoragePath(String storageKey) {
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

        return resolved;
    }

    /**
     * Removes path characters and limits the name stored for display.
     */
    private String sanitizeFilename(String originalFilename) {
        String filename = originalFilename == null ? "" : originalFilename;
        int separator = Math.max(filename.lastIndexOf('/'), filename.lastIndexOf('\\'));

        if (separator >= 0) {
            filename = filename.substring(separator + 1);
        }

        filename = filename.replaceAll("[\\r\\n\\t]", "")
                .replaceAll("[^A-Za-z0-9._ -]", "_")
                .trim();

        if (filename.isBlank()) {
            filename = "evidence";
        }

        if (filename.length() > 255) {
            filename = filename.substring(0, 255);
        }

        return filename;
    }

    /**
     * Calculates the lowercase SHA-256 hex digest of the file bytes.
     */
    private String sha256(byte[] content) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(content);
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }

    private boolean startsWith(byte[] content, byte[] signature) {
        if (content.length < signature.length) {
            return false;
        }

        for (int index = 0; index < signature.length; index++) {
            if (content[index] != signature[index]) {
                return false;
            }
        }

        return true;
    }

    private void deleteQuietly(Path storedFile) {
        try {
            Files.deleteIfExists(storedFile);
        } catch (IOException ignored) {
            // The original failure is more useful than a cleanup failure.
        }
    }

    /**
     * File type detected from content, independent of the client metadata.
     */
    private record DetectedFile(String contentType, String extension) {
    }

    /**
     * Download payload returned to the controller.
     *
     * @param resource stored file
     * @param contentType detected content type
     * @param downloadFilename sanitized original filename
     */
    public record EvidenceDownload(
            Resource resource,
            String contentType,
            String downloadFilename
    ) {
    }
}
