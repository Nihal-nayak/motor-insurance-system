
package com.motorinsurance.policy.controller;

import com.motorinsurance.policy.dto.PolicyValidationRequestDto;
import com.motorinsurance.policy.dto.PolicyValidationResponseDto;
import com.motorinsurance.policy.service.PolicyValidationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Exposes REST endpoints for preliminary insurance policy validation.
 *
 * Accepts accident and policy details and delegates validation
 * to PolicyValidationService.
 */
@RestController
@RequestMapping("/api/policies")
@RequiredArgsConstructor
public class PolicyValidationController {

    private final PolicyValidationService policyValidationService;

    /**
     * Validates policy conditions for a reported accident.
     *
     * @param request policy number, accident date, coverage type
     *                and reported loss
     * @return preliminary policy validation result
     */
    @PostMapping("/validate")
    public ResponseEntity<PolicyValidationResponseDto> validatePolicy(
            @Valid @RequestBody PolicyValidationRequestDto request) {

        PolicyValidationResponseDto response =
                policyValidationService.validatePolicy(request);

        return ResponseEntity.ok(response);
    }
}
