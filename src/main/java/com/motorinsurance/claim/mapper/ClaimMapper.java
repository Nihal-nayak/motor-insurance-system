
package com.motorinsurance.claim.mapper;

import com.motorinsurance.claim.dto.ClaimResponseDto;
import com.motorinsurance.claim.entity.Claim;
import org.mapstruct.Mapper;

/**
 * Maps Claim entities to response DTOs used by the REST API.
 *
 * Keeping mapping logic separate from the service makes the code
 * easier to maintain as the Claim entity and API response evolve.
 */
@Mapper(componentModel = "spring")
public interface ClaimMapper {

    /**
     * Converts a Claim entity into a ClaimResponseDto.
     *
     * MapStruct generates the implementation at compile time.
     * Fields with matching names and compatible types are mapped
     * automatically.
     *
     * @param claim the claim entity retrieved from the database
     * @return the DTO that can be returned by the REST API
     */
    ClaimResponseDto toResponseDto(Claim claim);
}

