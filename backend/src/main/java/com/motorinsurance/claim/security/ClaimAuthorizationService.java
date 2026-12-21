package com.motorinsurance.claim.security;

import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.exception.ClaimNotFoundException;
import com.motorinsurance.claim.repository.ClaimRepository;
import com.motorinsurance.customer.entity.Customer;
import com.motorinsurance.customer.repository.CustomerRepository;
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.exception.PolicyNotFoundException;
import com.motorinsurance.policy.repository.PolicyRepository;
import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.security.SecurityUtils;
import com.motorinsurance.user.enums.UserRole;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;

import java.util.Objects;

/**
 * Service responsible for fine-grained resource-level authorization checks.
 *
 * Enforces:
 * 1. POLICYHOLDER claim and policy ownership:
 *    Authenticated User ID -> Customer.user_id -> Customer.id == Policy.customer_id.
 * 2. ADJUSTER claim assignment isolation (claim.assignedAdjusterId == authenticatedUserId).
 * 3. ADMIN system-wide access privileges.
 * 4. Rejection of unassigned claims for ordinary adjusters.
 * 5. Complete resistance to request parameter spoofing.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class ClaimAuthorizationService {

    private final ClaimRepository claimRepository;
    private final PolicyRepository policyRepository;
    private final CustomerRepository customerRepository;

    /**
     * Resolves the Customer profile for the given user ID.
     *
     * @param userId authenticated user ID
     * @return Customer entity
     * @throws AccessDeniedException if no customer profile exists for this user
     */
    public Customer getCustomerForUserId(Long userId) {
        return customerRepository.findByUserId(userId)
                .orElseThrow(() -> {
                    log.warn("Access violation: No customer profile found for user ID {}", userId);
                    return new AccessDeniedException("Access denied: No customer profile found for user ID " + userId);
                });
    }

    /**
     * Verifies that the authenticated user has permission to view the claim and its
     * associated artifacts (evidence, assessments, activities, decisions).
     *
     * Rules:
     * - ADMIN: Allowed to access any claim.
     * - ADJUSTER: Allowed ONLY if assigned to the claim.
     * - POLICYHOLDER: Allowed ONLY if the policy belongs to this customer account.
     *
     * @param claimNumber unique claim identifier
     * @return the verified Claim entity
     * @throws ClaimNotFoundException if the claim does not exist
     * @throws AccessDeniedException if the caller lacks authorization (HTTP 403)
     */
    public Claim verifyCanAccessClaim(String claimNumber) {
        Claim claim = getClaimOrThrow(claimNumber);
        SecurityUser user = SecurityUtils.getRequiredCurrentUser();

        if (user.getRole() == UserRole.ADMIN) {
            return claim;
        }

        if (user.getRole() == UserRole.ADJUSTER) {
            verifyAdjusterAssigned(claim, user.getId());
            return claim;
        }

        if (user.getRole() == UserRole.POLICYHOLDER) {
            Customer customer = getCustomerForUserId(user.getId());
            verifyCustomerOwnsClaim(claim, customer.getId());
            return claim;
        }

        throw new AccessDeniedException("Unauthorized role for claim access: " + user.getRole());
    }

    /**
     * Verifies that the authenticated user is authorized to manage the claim
     * (trigger AI assessments, update lifecycle status, add activities, record decisions).
     *
     * Rules:
     * - ADMIN: Allowed.
     * - ADJUSTER: Allowed ONLY if actively assigned to the claim.
     * - POLICYHOLDER: Denied.
     *
     * @param claimNumber unique claim identifier
     * @return the verified Claim entity
     * @throws ClaimNotFoundException if the claim does not exist
     * @throws AccessDeniedException if the caller is not the assigned adjuster or admin (HTTP 403)
     */
    public Claim verifyCanManageClaim(String claimNumber) {
        Claim claim = getClaimOrThrow(claimNumber);
        SecurityUser user = SecurityUtils.getRequiredCurrentUser();

        if (user.getRole() == UserRole.ADMIN) {
            return claim;
        }

        if (user.getRole() == UserRole.ADJUSTER) {
            verifyAdjusterAssigned(claim, user.getId());
            return claim;
        }

        throw new AccessDeniedException("Access denied: Only the assigned adjuster or an administrator may manage this claim");
    }

    /**
     * Verifies that the authenticated user is authorized to upload evidence to the claim.
     *
     * Rules:
     * - ADMIN: Allowed.
     * - POLICYHOLDER: Allowed ONLY if they own the claim.
     * - ADJUSTER: Allowed ONLY if actively assigned to the claim.
     *
     * @param claimNumber unique claim identifier
     * @return the verified Claim entity
     * @throws ClaimNotFoundException if the claim does not exist
     * @throws AccessDeniedException if unauthorized (HTTP 403)
     */
    public Claim verifyCanUploadEvidence(String claimNumber) {
        Claim claim = getClaimOrThrow(claimNumber);
        SecurityUser user = SecurityUtils.getRequiredCurrentUser();

        if (user.getRole() == UserRole.ADMIN) {
            return claim;
        }

        if (user.getRole() == UserRole.POLICYHOLDER) {
            Customer customer = getCustomerForUserId(user.getId());
            verifyCustomerOwnsClaim(claim, customer.getId());
            return claim;
        }

        if (user.getRole() == UserRole.ADJUSTER) {
            verifyAdjusterAssigned(claim, user.getId());
            return claim;
        }

        throw new AccessDeniedException("Access denied: You are not authorized to upload evidence to claim " + claimNumber);
    }

    /**
     * Verifies that a policyholder owns the specified policy before submitting a claim (FNOL)
     * or inspecting policy details.
     *
     * Rules:
     * - ADMIN: Allowed.
     * - ADJUSTER: Allowed.
     * - POLICYHOLDER: Allowed ONLY if policy.customerId == customer.id (where customer.userId == user.id).
     *
     * @param policyNumber unique policy identifier
     * @return the verified Policy entity
     * @throws PolicyNotFoundException if the policy does not exist
     * @throws AccessDeniedException if the policyholder does not own this policy (HTTP 403)
     */
    public Policy verifyCanAccessPolicy(String policyNumber) {
        Policy policy = policyRepository.findByPolicyNumber(policyNumber)
                .orElseThrow(() -> new PolicyNotFoundException(policyNumber));

        SecurityUser user = SecurityUtils.getRequiredCurrentUser();

        if (user.getRole() == UserRole.ADMIN || user.getRole() == UserRole.ADJUSTER) {
            return policy;
        }

        if (user.getRole() == UserRole.POLICYHOLDER) {
            Customer customer = getCustomerForUserId(user.getId());
            if (!Objects.equals(policy.getCustomerId(), customer.getId())) {
                log.warn("Access violation: Customer {} (user {}) attempted to access policy {} owned by customer {}",
                        customer.getId(), user.getId(), policyNumber, policy.getCustomerId());
                throw new AccessDeniedException("Access denied: You do not own policy " + policyNumber);
            }
            return policy;
        }

        throw new AccessDeniedException("Access denied: Insufficient permissions for policy " + policyNumber);
    }

    /**
     * Confirms that the customer owns the claim by verifying the underlying policy.
     *
     * @param claim Claim entity
     * @param customerId ID of the customer (from customers table)
     */
    public void verifyCustomerOwnsClaim(Claim claim, Long customerId) {
        Policy policy = policyRepository.findById(claim.getPolicyId())
                .orElseThrow(() -> new PolicyNotFoundException("Policy ID " + claim.getPolicyId()));

        if (!Objects.equals(policy.getCustomerId(), customerId)) {
            log.warn("Access violation: Customer {} attempted to access claim {} owned by customer {}",
                    customerId, claim.getClaimNumber(), policy.getCustomerId());
            throw new AccessDeniedException("Access denied: You do not own claim " + claim.getClaimNumber());
        }
    }

    /**
     * Confirms that the adjuster is assigned to the claim.
     */
    public void verifyAdjusterAssigned(Claim claim, Long adjusterUserId) {
        if (claim.getAssignedAdjusterId() == null) {
            log.warn("Access violation: Adjuster {} attempted to access unassigned claim {}",
                    adjusterUserId, claim.getClaimNumber());
            throw new AccessDeniedException("Access denied: Claim " + claim.getClaimNumber() + " has no assigned adjuster");
        }

        if (!Objects.equals(claim.getAssignedAdjusterId(), adjusterUserId)) {
            log.warn("Access violation: Adjuster {} attempted to access claim {} assigned to adjuster {}",
                    adjusterUserId, claim.getClaimNumber(), claim.getAssignedAdjusterId());
            throw new AccessDeniedException("Access denied: Claim " + claim.getClaimNumber() + " is assigned to another adjuster");
        }
    }

    private Claim getClaimOrThrow(String claimNumber) {
        return claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() -> new ClaimNotFoundException(claimNumber));
    }
}
