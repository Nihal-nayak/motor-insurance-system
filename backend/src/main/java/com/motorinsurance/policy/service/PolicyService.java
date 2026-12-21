
package com.motorinsurance.policy.service;

import com.motorinsurance.customer.entity.Customer;
import com.motorinsurance.customer.repository.CustomerRepository;
import com.motorinsurance.policy.dto.PolicyResponseDto;
import com.motorinsurance.policy.entity.Coverage;
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.exception.PolicyNotFoundException;
import com.motorinsurance.policy.mapper.CoverageMapper;
import com.motorinsurance.policy.mapper.PolicyMapper;
import com.motorinsurance.policy.repository.CoverageRepository;
import com.motorinsurance.policy.repository.PolicyRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Handles application logic related to insurance policies.
 *
 * Retrieves policy information through PolicyRepository and
 * converts entities into API response DTOs using PolicyMapper,
 * enriched with associated coverage details.
 */
@Service
@RequiredArgsConstructor
public class PolicyService {

    private final PolicyRepository policyRepository;
    private final CoverageRepository coverageRepository;
    private final CustomerRepository customerRepository;
    private final PolicyMapper policyMapper;
    private final CoverageMapper coverageMapper;

    /**
     * Retrieves a policy using its unique policy number, including its coverages.
     *
     * @param policyNumber unique reference of the policy
     * @return policy information formatted as a response DTO
     * @throws PolicyNotFoundException if the policy does not exist
     */
    @Transactional(readOnly = true)
    public PolicyResponseDto getPolicyByNumber(String policyNumber) {

        // Find the policy or throw a meaningful exception if absent.
        Policy policy = policyRepository.findByPolicyNumber(policyNumber)
                .orElseThrow(
                        () -> new PolicyNotFoundException(policyNumber)
                );

        // Convert the database entity and enrich with coverages.
        return enrichPolicyWithCoverages(policy);
    }

    /**
     * Retrieves all policies belonging to the customer associated with the given user ID.
     * Follows the ownership chain: User ID -> Customer.user_id -> Customer.id -> Policy.customer_id.
     *
     * @param userId user account ID of the authenticated policyholder
     * @return list of policies owned by the customer
     */
    @Transactional(readOnly = true)
    public List<PolicyResponseDto> getPoliciesByUserId(Long userId) {
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("Access denied: No customer profile found for user ID " + userId));
        return getPoliciesByCustomerId(customer.getId());
    }

    /**
     * Retrieves all policies belonging to a specific customer, including their coverages.
     *
     * @param customerId ID of the customer (from customers table)
     * @return list of policies owned by the customer
     */
    @Transactional(readOnly = true)
    public List<PolicyResponseDto> getPoliciesByCustomerId(Long customerId) {
        List<Policy> policies = policyRepository.findByCustomerId(customerId);
        return policies.stream()
                .map(this::enrichPolicyWithCoverages)
                .toList();
    }

    /**
     * Maps a Policy entity to a PolicyResponseDto and attaches its coverages.
     */
    public PolicyResponseDto enrichPolicyWithCoverages(Policy policy) {
        PolicyResponseDto dto = policyMapper.toResponseDto(policy);
        List<Coverage> coverages = coverageRepository.findByPolicyId(policy.getId());
        dto.setCoverages(coverages.stream()
                .map(coverageMapper::toResponseDto)
                .toList());
        return dto;
    }
}
