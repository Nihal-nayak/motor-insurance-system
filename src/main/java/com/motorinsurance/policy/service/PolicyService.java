
package com.motorinsurance.policy.service;

import com.motorinsurance.policy.dto.PolicyResponseDto;
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.exception.PolicyNotFoundException;
import com.motorinsurance.policy.mapper.PolicyMapper;
import com.motorinsurance.policy.repository.PolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Handles application logic related to insurance policies.
 *
 * Retrieves policy information through PolicyRepository and
 * converts entities into API response DTOs using PolicyMapper.
 */
@Service
@RequiredArgsConstructor
public class PolicyService {

    private final PolicyRepository policyRepository;
    private final PolicyMapper policyMapper;

    /**
     * Retrieves a policy using its unique policy number.
     *
     * @param policyNumber unique reference of the policy
     * @return policy information formatted as a response DTO
     * @throws PolicyNotFoundException if the policy does not exist
     */
    public PolicyResponseDto getPolicyByNumber(String policyNumber) {

        // Find the policy or throw a meaningful exception if absent.
        Policy policy = policyRepository.findByPolicyNumber(policyNumber)
                .orElseThrow(
                        () -> new PolicyNotFoundException(policyNumber)
                );

        // Convert the database entity into the API response format.
        return policyMapper.toResponseDto(policy);
    }
}
