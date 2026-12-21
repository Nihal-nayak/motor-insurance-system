package com.motorinsurance.claim.assessment.repository;

import com.motorinsurance.claim.assessment.entity.DamageAssessment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Repository for performing database operations on damage assessment records.
 *
 * Spring Data JPA provides standard CRUD operations automatically.
 */
@Repository
public interface DamageAssessmentRepository
        extends JpaRepository<DamageAssessment, Long> {

    /**
     * Retrieves all assessments belonging to a claim,
     * ordered by creation time (newest first).
     *
     * @param claimId ID of the claim
     * @return assessments belonging to that claim
     */
    List<DamageAssessment> findByClaimIdOrderByCreatedAtDesc(Long claimId);

    /**
     * Retrieves one assessment only when it belongs to the given claim.
     *
     * @param id assessment identifier
     * @param claimId ID of the claim
     * @return matching assessment, if it belongs to the claim
     */
    Optional<DamageAssessment> findByIdAndClaimId(Long id, Long claimId);
}
