
package com.motorinsurance.claim.activity.mapper;

import com.motorinsurance.claim.activity.dto.ClaimActivityResponseDto;
import com.motorinsurance.claim.activity.entity.ClaimActivity;

import org.mapstruct.Mapper;

/**
 * Mapper responsible for converting ClaimActivity entities
 * into ClaimActivityResponseDto objects.
 *
 * MapStruct automatically generates the implementation
 * during compilation.
 */
@Mapper(componentModel = "spring")
public interface ClaimActivityMapper {

    /**
     * Converts a ClaimActivity entity into a response DTO.
     *
     * Fields with matching names and compatible types
     * are mapped automatically by MapStruct.
     *
     * @param activity claim activity entity
     * @return activity response DTO
     */
    ClaimActivityResponseDto toResponseDto(ClaimActivity activity);
}
