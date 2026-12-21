
package com.motorinsurance.claim.service;

import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.enums.ClaimStatus;
import com.motorinsurance.claim.exception.ClaimNotFoundException;
import com.motorinsurance.claim.exception.InvalidClaimStatusTransitionException;
import com.motorinsurance.claim.repository.ClaimRepository;

import com.motorinsurance.audit.service.AuditLogService;
import com.motorinsurance.security.SecurityUtils;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import com.motorinsurance.user.service.UserService;
import lombok.RequiredArgsConstructor;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Handles claim lifecycle management.
 *
 * This service controls the movement of claims between different
 * lifecycle statuses and prevents invalid status transitions.
 *
 * Example:
 * FNOL_RECEIVED -> UNDER_REVIEW -> INVESTIGATION -> APPROVED
 */
@Service
@RequiredArgsConstructor
public class ClaimWorkflowService {

    // Repository used to retrieve and update claim records.
    private final ClaimRepository claimRepository;
    // Service used to validate adjuster eligibility before assignment.
    private final UserService userService;
    // Records assignment and closure without storing secrets.
    private final AuditLogService auditLogService;

    /**
     * Defines the permitted next statuses for each current claim status.
     *
     * This ensures that claims follow the expected insurance workflow
     * instead of allowing arbitrary status changes.
     */
    private static final Map<ClaimStatus, Set<ClaimStatus>> ALLOWED_TRANSITIONS =
            Map.of(
                    ClaimStatus.FNOL_RECEIVED,
                    Set.of(ClaimStatus.UNDER_REVIEW),

                    ClaimStatus.UNDER_REVIEW,
                    Set.of(
                            ClaimStatus.INVESTIGATION,
                            ClaimStatus.APPROVED,
                            ClaimStatus.REJECTED
                    ),

                    ClaimStatus.INVESTIGATION,
                    Set.of(
                            ClaimStatus.APPROVED,
                            ClaimStatus.REJECTED
                    ),

                    ClaimStatus.APPROVED,
                    Set.of(ClaimStatus.SETTLEMENT_PENDING),

                    ClaimStatus.REJECTED,
                    Set.of(ClaimStatus.CLOSED),

                    ClaimStatus.SETTLEMENT_PENDING,
                    Set.of(ClaimStatus.SETTLED),

                    ClaimStatus.SETTLED,
                    Set.of(ClaimStatus.CLOSED),

                    ClaimStatus.CLOSED,
                    Set.of()
            );

    /**
     * Updates the lifecycle status of an existing claim.
     *
     * @param claimNumber unique claim identifier
     * @param newStatus requested new claim status
     * @return updated Claim entity
     * @throws ClaimNotFoundException if the claim does not exist
     * @throws InvalidClaimStatusTransitionException if the transition is invalid
     */
    @Transactional
    public Claim updateClaimStatus(
            String claimNumber,
            ClaimStatus newStatus) {

        // Step 1: Retrieve the claim using its unique claim number.
        Claim claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() ->
                        new ClaimNotFoundException(claimNumber));

        // Step 2: Get the current lifecycle status of the claim.
        ClaimStatus currentStatus = claim.getStatus();

        // Step 3: Check whether the requested transition is permitted.
        Set<ClaimStatus> allowedStatuses =
                ALLOWED_TRANSITIONS.get(currentStatus);

        if (allowedStatuses == null || !allowedStatuses.contains(newStatus)) {

            // Reject invalid transitions instead of modifying the claim.
            throw new InvalidClaimStatusTransitionException(
                    String.valueOf(currentStatus),
                    String.valueOf(newStatus)
            );
        }

        // Step 4: Apply the new status to the claim.
        claim.setStatus(newStatus);

        // Step 5: Save and return the updated claim.
        return claimRepository.save(claim);
    }

    /**
     * Lists claims that are waiting for an administrator to assign an adjuster.
     *
     * @return claims whose assignedAdjusterId is null
     */
    @Transactional(readOnly = true)
    public List<Claim> listUnassignedClaims() {
        requireAdmin();
        return claimRepository.findByAssignedAdjusterIdIsNull();
    }

    /**
     * Lists claims assigned to the currently authenticated adjuster or administrator.
     *
     * @return claims whose assignedAdjusterId matches the authenticated user ID
     */
    @Transactional(readOnly = true)
    public List<Claim> listAssignedClaims() {
        requireAdjusterOrAdmin();
        Long currentUserId = SecurityUtils.getCurrentUserId();
        return claimRepository.findByAssignedAdjusterId(currentUserId);
    }

    /**
     * Closes a rejected or settled claim.
     *
     * Any other current status is rejected by the existing transition rules.
     *
     * @param claimNumber unique claim identifier
     * @return closed claim
     */
    @Transactional
    public Claim closeClaim(String claimNumber) {
        Claim closedClaim = updateClaimStatus(claimNumber, ClaimStatus.CLOSED);

        auditLogService.record(
                SecurityUtils.getCurrentUserId(),
                closedClaim.getId(),
                "CLAIM_CLOSED",
                "{\"claimNumber\":\"" + closedClaim.getClaimNumber() + "\"}"
        );

        return closedClaim;
    }

    /**
     * Assigns an eligible insurance adjuster to an existing claim.
     *
     * The adjuster must exist, have an active account,
     * and possess the ADJUSTER role.
     *
     * @param claimNumber unique identifier of the claim
     * @param adjusterId ID of the user being assigned
     * @return updated Claim entity
     */
    @Transactional
    public Claim assignAdjuster(String claimNumber, Long adjusterId) {

        requireAdmin();

        // Step 1: Retrieve the claim using its unique claim number.
        Claim claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() ->
                        new ClaimNotFoundException(claimNumber));

        // Step 2: Validate that the selected user is an active adjuster.
        User adjuster = userService.getActiveAdjuster(adjusterId);

        // Step 3: Assign the validated adjuster's ID to the claim.
        claim.setAssignedAdjusterId(adjuster.getId());

        // Step 4: Save the assignment.
        Claim savedClaim = claimRepository.save(claim);

        auditLogService.record(
                SecurityUtils.getCurrentUserId(),
                savedClaim.getId(),
                "CLAIM_ASSIGNED",
                "{\"claimNumber\":\"" + savedClaim.getClaimNumber()
                        + "\",\"adjusterId\":" + adjuster.getId() + "}"
        );

        return savedClaim;
    }

    /**
     * Assignment is an administrative action. Adjusters and policyholders
     * cannot assign or reassign claims.
     */
    private void requireAdmin() {
        if (SecurityUtils.getCurrentUserRole() != UserRole.ADMIN) {
            throw new AccessDeniedException(
                    "Only an administrator can assign adjusters"
            );
        }
    }

    /**
     * Only adjusters and administrators can view assigned claims.
     */
    private void requireAdjusterOrAdmin() {
        UserRole role = SecurityUtils.getCurrentUserRole();
        if (role != UserRole.ADJUSTER && role != UserRole.ADMIN) {
            throw new AccessDeniedException(
                    "Only adjusters and administrators can view assigned claims"
            );
        }
    }

}

