
package com.motorinsurance.claim.repository;

import com.motorinsurance.claim.entity.Claim;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ClaimRepository extends JpaRepository<Claim, Long> {

    Optional<Claim> findByClaimNumber(String claimNumber);

    // Checks whether a claim number already exists.
    boolean existsByClaimNumber(String claimNumber);

    /**
     * Claims that do not yet have an adjuster.
     */
    List<Claim> findByAssignedAdjusterIdIsNull();

    /**
     * Claims assigned to a specific insurance adjuster.
     */
    List<Claim> findByAssignedAdjusterId(Long assignedAdjusterId);

    /**
     * Claims registered against one policy.
     */
    List<Claim> findByPolicyId(Long policyId);

}
