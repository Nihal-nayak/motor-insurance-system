
package com.motorinsurance.policy.controller;

import com.motorinsurance.claim.security.ClaimAuthorizationService;
import com.motorinsurance.policy.dto.PolicyResponseDto;
import com.motorinsurance.policy.service.PolicyService;
import com.motorinsurance.security.SecurityUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Exposes REST API endpoints for retrieving insurance policies.
 *
 * Accepts HTTP requests and delegates application logic to PolicyService.
 */
@RestController
@RequestMapping("/api/policies")
@RequiredArgsConstructor
public class PolicyController {

    private final PolicyService policyService;
    private final ClaimAuthorizationService claimAuthorizationService;

    /**
     * Retrieves all policies belonging to the currently authenticated policyholder.
     *
     * Example: GET /api/policies/my
     *
     * @return list of policies owned by the authenticated customer
     */
    @GetMapping("/my")
    @PreAuthorize("hasRole('POLICYHOLDER')")
    public List<PolicyResponseDto> getMyPolicies() {
        Long userId = SecurityUtils.getCurrentUserId();
        return policyService.getPoliciesByUserId(userId);
    }

    /**
     * Retrieves a policy by its unique policy number.
     *
     * Example: GET /api/policies/POL-1001
     *
     * @param policyNumber unique policy number supplied in the URL
     * @return policy details formatted as a response DTO
     */
    @GetMapping("/{policyNumber}")
    @PreAuthorize("hasAnyRole('POLICYHOLDER', 'ADJUSTER', 'ADMIN')")
    public PolicyResponseDto getPolicyByNumber(
            @PathVariable String policyNumber) {

        claimAuthorizationService.verifyCanAccessPolicy(policyNumber);

        return policyService.getPolicyByNumber(policyNumber);
    }
}

