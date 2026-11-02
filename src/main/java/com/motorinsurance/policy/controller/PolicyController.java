
package com.motorinsurance.policy.controller;

import com.motorinsurance.policy.dto.PolicyResponseDto;
import com.motorinsurance.policy.service.PolicyService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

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

    /**
     * Retrieves a policy by its unique policy number.
     *
     * Example: GET /api/policies/POL-1001
     *
     * @param policyNumber unique policy number supplied in the URL
     * @return policy details formatted as a response DTO
     */
    @GetMapping("/{policyNumber}")
    public PolicyResponseDto getPolicyByNumber(
            @PathVariable String policyNumber) {

        return policyService.getPolicyByNumber(policyNumber);
    }
}

