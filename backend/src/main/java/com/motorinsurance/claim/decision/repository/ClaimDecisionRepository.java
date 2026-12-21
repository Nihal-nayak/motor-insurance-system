package com.motorinsurance.claim.decision.repository;

import com.motorinsurance.claim.decision.entity.ClaimDecision;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for performing database operations on claim decisions.
 *
 * Spring Data JPA provides standard CRUD operations automatically.
 */
@Repository
public interface ClaimDecisionRepository
        extends JpaRepository<ClaimDecision, Long> {

    /**
     * Retrieves all decisions associated with a particular claim.
     *
     * Spring Data JPA generates the query using the claimId field.
     *
     * @param claimId ID of the claim
     * @return list of decisions belonging to that claim
     */
    List<ClaimDecision> findByClaimId(Long claimId);

    /**
     * Retrieves all decisions for a claim ordered by decision time,
     * with the newest decision first.
     *
     * @param claimId ID of the claim
     * @return claim decisions sorted by decidedAt descending
     */
    List<ClaimDecision> findByClaimIdOrderByDecidedAtDesc(Long claimId);

    /**
     * Checks whether a final decision has already been recorded
     * for the given claim.
     *
     * @param claimId ID of the claim
     * @return true if at least one decision exists for the claim
     */
    boolean existsByClaimId(Long claimId);
}
