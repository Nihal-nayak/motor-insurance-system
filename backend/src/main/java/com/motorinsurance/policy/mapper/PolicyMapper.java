
package com.motorinsurance.policy.mapper;

import com.motorinsurance.policy.dto.PolicyResponseDto;
import com.motorinsurance.policy.entity.Policy;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

/**
 * Converts policy entities into DTOs for API responses.
 *
 * MapStruct generates the implementation during compilation,
 * avoiding the need to write repetitive field-copying code.
 */
@Mapper(componentModel = "spring")
public interface PolicyMapper {

    /**
     * Converts a Policy entity into a PolicyResponseDto.
     *
     * Fields with matching names and compatible types are mapped
     * automatically by MapStruct.
     *
     * @param policy policy entity retrieved from the database
     * @return policy information formatted for the API
     */
    @Mapping(target = "coverages", ignore = true)
    PolicyResponseDto toResponseDto(Policy policy);
}
