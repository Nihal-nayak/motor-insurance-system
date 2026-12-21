package com.motorinsurance.claim.settlement.mapper;

import com.motorinsurance.claim.settlement.dto.SettlementResponseDto;
import com.motorinsurance.claim.settlement.entity.Settlement;

import org.mapstruct.Mapper;

/**
 * Maps settlement entities to API responses.
 */
@Mapper(componentModel = "spring")
public interface SettlementMapper {

    SettlementResponseDto toResponseDto(Settlement settlement);
}
