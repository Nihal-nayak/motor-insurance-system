package com.motorinsurance.claim.evidence.mapper;

import com.motorinsurance.claim.evidence.dto.ClaimEvidenceResponseDto;
import com.motorinsurance.claim.evidence.entity.ClaimEvidence;

import org.mapstruct.Mapper;

/**
 * Mapper responsible for converting ClaimEvidence entities
 * into ClaimEvidenceResponseDto objects.
 *
 * MapStruct automatically generates the implementation
 * during compilation. The storage key is not part of the
 * response DTO and is therefore not exposed.
 */
@Mapper(componentModel = "spring")
public interface ClaimEvidenceMapper {

    /**
     * Converts a ClaimEvidence entity into a response DTO.
     *
     * @param evidence claim evidence entity
     * @return evidence metadata response
     */
    ClaimEvidenceResponseDto toResponseDto(ClaimEvidence evidence);
}
