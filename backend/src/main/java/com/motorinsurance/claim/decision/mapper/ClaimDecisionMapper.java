package com.motorinsurance.claim.decision.mapper;

import com.motorinsurance.claim.decision.dto.ClaimDecisionResponseDto;
import com.motorinsurance.claim.decision.entity.ClaimDecision;

import org.mapstruct.Mapper;

/**
 * Mapper responsible for converting ClaimDecision entities
 * into ClaimDecisionResponseDto objects.
 *
 * MapStruct automatically generates the implementation
 * during compilation.
 */
@Mapper(componentModel = "spring")
public interface ClaimDecisionMapper {

    /**
     * Converts a ClaimDecision entity into a response DTO.
     *
     * Fields with matching names and compatible types
     * are mapped automatically by MapStruct.
     *
     * @param decision claim decision entity
     * @return decision response DTO
     */
    ClaimDecisionResponseDto toResponseDto(ClaimDecision decision);
}
