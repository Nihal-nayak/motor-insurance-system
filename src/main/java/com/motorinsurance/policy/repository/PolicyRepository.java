
package com.motorinsurance.policy.repository;

import com.motorinsurance.policy.entity.Policy;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

/**
 * Provides database operations for insurance policies.
 *
 * Spring Data JPA automatically implements this interface,
 * so we don't need to write SQL for these basic queries.
 */
public interface PolicyRepository extends JpaRepository<Policy, Long> {

    /**
     * Finds a policy using its unique policy number.
     *
     * Example: POL-1001
     *
     * @param policyNumber unique reference of the policy
     * @return the matching policy, or an empty Optional if not found
     */
    Optional<Policy> findByPolicyNumber(String policyNumber);
}
