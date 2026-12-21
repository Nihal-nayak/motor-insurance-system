package com.motorinsurance.claim.evidence.repository;

import com.motorinsurance.claim.evidence.entity.ClaimEvidence;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for performing database operations on claim evidence metadata.
 *
 * Spring Data JPA provides standard CRUD operations automatically.
 * File bytes are stored on disk, not through this repository.
 */
@Repository
public interface ClaimEvidenceRepository
        extends JpaRepository<ClaimEvidence, Long> {

    /**
     * Retrieves all evidence records associated with a claim.
     *
     * @param claimId ID of the claim
     * @return evidence metadata belonging to that claim
     */
    List<ClaimEvidence> findByClaimId(Long claimId);

    /**
     * Retrieves one evidence record only when it belongs to the given claim.
     *
     * @param id evidence identifier
     * @param claimId ID of the claim
     * @return matching evidence, if it belongs to the claim
     */
    Optional<ClaimEvidence> findByIdAndClaimId(Long id, Long claimId);

    /**
     * Checks whether an evidence record belongs to a particular claim.
     *
     * @param id evidence identifier
     * @param claimId ID of the claim
     * @return true when the evidence exists for that claim
     */
    boolean existsByIdAndClaimId(Long id, Long claimId);
}
