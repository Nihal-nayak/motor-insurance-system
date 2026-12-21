package com.motorinsurance.claim.evidence.service;

import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.evidence.dto.ClaimEvidenceResponseDto;
import com.motorinsurance.claim.evidence.entity.ClaimEvidence;
import com.motorinsurance.claim.evidence.enums.EvidenceType;
import com.motorinsurance.claim.evidence.mapper.ClaimEvidenceMapper;
import com.motorinsurance.claim.evidence.repository.ClaimEvidenceRepository;
import com.motorinsurance.claim.exception.ClaimNotFoundException;
import com.motorinsurance.claim.repository.ClaimRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.io.TempDir;

import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for claim evidence upload, lookup and download rules.
 */
@ExtendWith(MockitoExtension.class)
class ClaimEvidenceServiceTest {

    private static final byte[] JPEG = {
            (byte) 0xFF, (byte) 0xD8, (byte) 0xFF, 0x00, 0x11
    };

    private static final byte[] PNG = {
            (byte) 0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0x00
    };

    @TempDir
    Path storageDirectory;

    @Mock
    private ClaimEvidenceRepository claimEvidenceRepository;

    @Mock
    private ClaimRepository claimRepository;

    @Mock
    private ClaimEvidenceMapper claimEvidenceMapper;

    private ClaimEvidenceService claimEvidenceService;

    private Claim claim;

    @BeforeEach
    void setUp() {
        claimEvidenceService = new ClaimEvidenceService(
                claimEvidenceRepository,
                claimRepository,
                claimEvidenceMapper,
                storageDirectory
        );

        claim = Claim.builder()
                .id(7L)
                .claimNumber("CLM-1001")
                .build();
    }

    @Test
    void shouldUploadJpegEvenWhenClientContentTypeIsWrong() throws Exception {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "..\\photos\\front bumper.jpg",
                "text/plain",
                JPEG
        );

        ClaimEvidenceResponseDto response = ClaimEvidenceResponseDto.builder()
                .id(4L)
                .claimId(7L)
                .build();

        when(claimRepository.findByClaimNumber("CLM-1001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.save(any(ClaimEvidence.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(claimEvidenceMapper.toResponseDto(any(ClaimEvidence.class)))
                .thenReturn(response);

        ClaimEvidenceResponseDto result = claimEvidenceService.uploadEvidence(
                "CLM-1001",
                file,
                "VEHICLE_DAMAGE_PHOTO",
                2L
        );

        assertEquals(response, result);

        ArgumentCaptor<ClaimEvidence> captor =
                ArgumentCaptor.forClass(ClaimEvidence.class);
        verify(claimEvidenceRepository).save(captor.capture());

        ClaimEvidence saved = captor.getValue();
        assertEquals(7L, saved.getClaimId());
        assertEquals(2L, saved.getUploadedBy());
        assertEquals(EvidenceType.VEHICLE_DAMAGE_PHOTO, saved.getEvidenceType());
        assertEquals("image/jpeg", saved.getContentType());
        assertEquals("front bumper.jpg", saved.getOriginalFilename());
        assertEquals(64, saved.getContentHash().length());
        assertTrue(saved.getStorageKey().endsWith(".jpg"));

        Path storedFile = storageDirectory.resolve(saved.getStorageKey());
        assertTrue(storedFile.startsWith(storageDirectory));
        assertArrayEquals(JPEG, Files.readAllBytes(storedFile));
    }

    @Test
    void shouldUploadPng() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "scene.png",
                "application/octet-stream",
                PNG
        );

        when(claimRepository.findByClaimNumber("CLM-1001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.save(any(ClaimEvidence.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(claimEvidenceMapper.toResponseDto(any(ClaimEvidence.class)))
                .thenReturn(ClaimEvidenceResponseDto.builder().id(1L).build());

        claimEvidenceService.uploadEvidence(
                "CLM-1001",
                file,
                "ACCIDENT_PHOTO",
                3L
        );

        ArgumentCaptor<ClaimEvidence> captor =
                ArgumentCaptor.forClass(ClaimEvidence.class);
        verify(claimEvidenceRepository).save(captor.capture());
        assertEquals("image/png", captor.getValue().getContentType());
        assertTrue(captor.getValue().getStorageKey().endsWith(".png"));
    }

    @Test
    void shouldRejectUploadWhenClaimDoesNotExist() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "photo.jpg",
                "image/jpeg",
                JPEG
        );

        when(claimRepository.findByClaimNumber("CLM-MISSING"))
                .thenReturn(Optional.empty());

        assertThrows(
                ClaimNotFoundException.class,
                () -> claimEvidenceService.uploadEvidence(
                        "CLM-MISSING",
                        file,
                        "ACCIDENT_PHOTO",
                        2L
                )
        );

        verify(claimEvidenceRepository, never()).save(any());
    }

    @Test
    void shouldRejectEmptyFile() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "photo.jpg",
                "image/jpeg",
                new byte[0]
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> claimEvidenceService.uploadEvidence(
                        "CLM-1001",
                        file,
                        "ACCIDENT_PHOTO",
                        2L
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(claimRepository, never()).findByClaimNumber(any());
    }

    @Test
    void shouldRejectFileWhoseSignatureDoesNotMatchItsName() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "photo.jpg",
                "image/jpeg",
                "not-an-image".getBytes()
        );

        when(claimRepository.findByClaimNumber("CLM-1001"))
                .thenReturn(Optional.of(claim));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> claimEvidenceService.uploadEvidence(
                        "CLM-1001",
                        file,
                        "ACCIDENT_PHOTO",
                        2L
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(claimEvidenceRepository, never()).save(any());
    }

    @Test
    void shouldRejectInvalidEvidenceType() {
        MockMultipartFile file = new MockMultipartFile(
                "file",
                "photo.jpg",
                "image/jpeg",
                JPEG
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> claimEvidenceService.uploadEvidence(
                        "CLM-1001",
                        file,
                        "NOT_A_TYPE",
                        2L
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(claimRepository, never()).findByClaimNumber(any());
    }

    @Test
    void shouldRejectFileLargerThanTenMegabytes() {
        byte[] oversized = new byte[(10 * 1024 * 1024) + 1];
        oversized[0] = (byte) 0xFF;
        oversized[1] = (byte) 0xD8;
        oversized[2] = (byte) 0xFF;

        MockMultipartFile file = new MockMultipartFile(
                "file",
                "large.jpg",
                "image/jpeg",
                oversized
        );

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> claimEvidenceService.uploadEvidence(
                        "CLM-1001",
                        file,
                        "ACCIDENT_PHOTO",
                        2L
                )
        );

        assertEquals(HttpStatus.PAYLOAD_TOO_LARGE, exception.getStatusCode());
        verify(claimRepository, never()).findByClaimNumber(any());
    }

    @Test
    void shouldReturnNotFoundWhenEvidenceDoesNotBelongToClaim() {
        when(claimRepository.findByClaimNumber("CLM-1001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(99L, 7L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> claimEvidenceService.getEvidenceMetadata("CLM-1001", 99L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void shouldDownloadStoredFile() throws Exception {
        Path storedFile = storageDirectory.resolve("safe-file.jpg");
        Files.write(storedFile, JPEG);

        ClaimEvidence evidence = ClaimEvidence.builder()
                .id(5L)
                .claimId(7L)
                .storageKey("safe-file.jpg")
                .originalFilename("front.jpg")
                .contentType("image/jpeg")
                .build();

        when(claimRepository.findByClaimNumber("CLM-1001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(5L, 7L))
                .thenReturn(Optional.of(evidence));

        ClaimEvidenceService.EvidenceDownload download =
                claimEvidenceService.downloadEvidence("CLM-1001", 5L);

        assertEquals("image/jpeg", download.contentType());
        assertEquals("front.jpg", download.downloadFilename());
        assertArrayEquals(JPEG, download.resource().getContentAsByteArray());
    }

    @Test
    void shouldRejectPathTraversalStorageKey() {
        ClaimEvidence evidence = ClaimEvidence.builder()
                .id(5L)
                .claimId(7L)
                .storageKey("../secret.txt")
                .originalFilename("secret.txt")
                .contentType("text/plain")
                .build();

        when(claimRepository.findByClaimNumber("CLM-1001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(5L, 7L))
                .thenReturn(Optional.of(evidence));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> claimEvidenceService.downloadEvidence("CLM-1001", 5L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    @Test
    void shouldReturnNotFoundWhenStoredFileIsMissing() {
        ClaimEvidence evidence = ClaimEvidence.builder()
                .id(5L)
                .claimId(7L)
                .storageKey("missing-file.jpg")
                .originalFilename("front.jpg")
                .contentType("image/jpeg")
                .build();

        when(claimRepository.findByClaimNumber("CLM-1001"))
                .thenReturn(Optional.of(claim));
        when(claimEvidenceRepository.findByIdAndClaimId(5L, 7L))
                .thenReturn(Optional.of(evidence));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> claimEvidenceService.downloadEvidence("CLM-1001", 5L)
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }
}
