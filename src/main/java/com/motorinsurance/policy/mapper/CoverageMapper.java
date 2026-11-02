
package com.motorinsurance.policy.mapper;

import com.motorinsurance.policy.dto.CoverageResponseDto;
import com.motorinsurance.policy.entity.Coverage;
import org.mapstruct.Mapper;

/**
 * Converts Coverage entities into DTOs for REST API responses.
 *
 * MapStruct generates the implementation during compilation,
 * eliminating repetitive manual field mapping.
 */
@Mapper(componentModel = "spring")
public interface CoverageMapper {

    /**
     * Converts a Coverage entity into a response DTO.
     *
     * Fields with matching names and compatible types are
     * automatically mapped by MapStruct.
     *
     * @param coverage coverage entity retrieved from the database
     * @return coverage information formatted for the API
     */
    CoverageResponseDto toResponseDto(Coverage coverage);
}
