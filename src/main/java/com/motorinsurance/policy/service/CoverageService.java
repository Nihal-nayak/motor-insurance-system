
package com.motorinsurance.policy.service;

import com.motorinsurance.policy.dto.CoverageResponseDto;
import com.motorinsurance.policy.entity.Coverage;
import com.motorinsurance.policy.mapper.CoverageMapper;
import com.motorinsurance.policy.repository.CoverageRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * Handles application logic related to insurance coverages.
 *
 * Retrieves coverage records for a policy and converts them
 * into DTOs before returning them to the API layer.
 */
@Service
@RequiredArgsConstructor
public class CoverageService {

    private final CoverageRepository coverageRepository;
    private final CoverageMapper coverageMapper;

    /**
     * Retrieves all coverages associated with a policy.
     *
     * @param policyId database ID of the insurance policy
     * @return list of coverage details formatted as response DTOs
     */
    public List<CoverageResponseDto> getCoveragesByPolicyId(Long policyId) {

        // Fetch all coverage records linked to the requested policy.
        List<Coverage> coverages = coverageRepository.findByPolicyId(policyId);

        // Convert each coverage entity into its corresponding DTO.
        return coverages.stream()
                .map(coverageMapper::toResponseDto)
                .toList();
    }
}
