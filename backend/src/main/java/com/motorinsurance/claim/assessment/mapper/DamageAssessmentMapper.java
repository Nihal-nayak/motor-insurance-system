package com.motorinsurance.claim.assessment.mapper;

import com.motorinsurance.claim.assessment.dto.DamageAssessmentResponseDto;
import com.motorinsurance.claim.assessment.entity.DamageAssessment;

import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.math.BigDecimal;

/**
 * Mapper responsible for converting DamageAssessment entities
 * into DamageAssessmentResponseDto objects.
 *
 * MapStruct automatically generates the implementation
 * during compilation.
 */
@Mapper(componentModel = "spring")
public interface DamageAssessmentMapper {

    /**
     * Converts a DamageAssessment entity into a response DTO.
     *
     * @param assessment damage assessment entity
     * @return assessment response DTO
     */
    @Mapping(target = "confidenceAvailable", expression = "java(assessment.getAssessmentStatus() == com.motorinsurance.claim.assessment.enums.AssessmentStatus.COMPLETED)")
    DamageAssessmentResponseDto toResponseDto(DamageAssessment assessment);

    default Double mapBigDecimalToDouble(BigDecimal value) {
        return value != null ? value.doubleValue() : null;
    }
}
