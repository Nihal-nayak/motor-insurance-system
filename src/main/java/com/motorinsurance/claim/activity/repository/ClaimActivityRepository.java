
package com.motorinsurance.claim.activity.repository;

import com.motorinsurance.claim.activity.entity.ClaimActivity;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * Repository for performing database operations on claim activities.
 *
 * Spring Data JPA provides standard CRUD operations automatically.
 */
@Repository
public interface ClaimActivityRepository
        extends JpaRepository<ClaimActivity, Long> {

    /**
     * Retrieves all activities associated with a particular claim.
     *
     * Spring Data JPA generates the query using the claimId field.
     *
     * @param claimId ID of the claim
     * @return list of activities belonging to that claim
     */
    List<ClaimActivity> findByClaimId(Long claimId);

    /**
     * Retrieves activities assigned to a particular user.
     *
     * @param assignedUserId ID of the assigned user
     * @return list of activities assigned to that user
     */
    List<ClaimActivity> findByAssignedUserId(Long assignedUserId);
}
