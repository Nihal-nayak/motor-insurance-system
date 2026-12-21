
package com.motorinsurance.policy.repository;
import com.motorinsurance.policy.entity.Coverage;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

/**
 * Provides database operations for insurance coverage records.
 * Spring Data JPA generates the repository implementation
 * automatically at application startup.
 */
public interface CoverageRepository extends JpaRepository<Coverage, Long> {

    /**
     * Retrieves all coverage records associated with a policy.
     * Example: policy ID 1 returns the coverages linked to POL-1001.
     *
     * @param policyId database ID of the insurance policy
     * @return list of coverages belonging to that policy
     */
    List<Coverage> findByPolicyId(Long policyId);
}
