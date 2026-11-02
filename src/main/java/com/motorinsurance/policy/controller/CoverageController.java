
package com.motorinsurance.policy.controller;

import com.motorinsurance.policy.dto.CoverageResponseDto;
import com.motorinsurance.policy.service.CoverageService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Exposes REST API endpoints for retrieving insurance coverages.
 *
 * Delegates application logic to CoverageService and returns
 * coverage information as response DTOs.
 */
@RestController
@RequestMapping("/api/coverages")
@RequiredArgsConstructor
public class CoverageController {

    private final CoverageService coverageService;

    /**
     * Retrieves all coverages associated with a policy.
     *
     * Example: GET /api/coverages/policy/1
     *
     * @param policyId database ID of the insurance policy
     * @return list of coverage details
     */
    @GetMapping("/policy/{policyId}")
    public List<CoverageResponseDto> getCoveragesByPolicyId(
            @PathVariable Long policyId) {

        return coverageService.getCoveragesByPolicyId(policyId);
    }
}
