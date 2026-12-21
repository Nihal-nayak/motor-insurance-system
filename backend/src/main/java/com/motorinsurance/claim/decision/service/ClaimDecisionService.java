package com.motorinsurance.claim.decision.service;

import com.motorinsurance.claim.decision.dto.ClaimDecisionResponseDto;
import com.motorinsurance.claim.decision.dto.CreateClaimDecisionRequestDto;
import com.motorinsurance.claim.decision.entity.ClaimDecision;
import com.motorinsurance.claim.decision.enums.DecisionType;
import com.motorinsurance.claim.decision.mapper.ClaimDecisionMapper;
import com.motorinsurance.claim.decision.repository.ClaimDecisionRepository;

import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.enums.ClaimStatus;
import com.motorinsurance.claim.exception.ClaimNotFoundException;
import com.motorinsurance.claim.repository.ClaimRepository;
import com.motorinsurance.claim.service.ClaimWorkflowService;

import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.service.UserService;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * Service responsible for recording and retrieving claim decisions.
 *
 * A decision is a final approve/reject outcome that also advances
 * the claim lifecycle through ClaimWorkflowService.
 */
@Service
@RequiredArgsConstructor
public class ClaimDecisionService {

    // Claim statuses from which a final decision may be recorded.
    private static final Set<ClaimStatus> DECISION_ELIGIBLE_STATUSES =
            EnumSet.of(ClaimStatus.UNDER_REVIEW, ClaimStatus.INVESTIGATION);

    // Repository used to persist and query claim decisions.
    private final ClaimDecisionRepository claimDecisionRepository;

    // Repository used to verify that a claim exists.
    private final ClaimRepository claimRepository;

    // Workflow service used to apply claim status transitions.
    private final ClaimWorkflowService claimWorkflowService;

    // Service used to validate the deciding adjuster.
    private final UserService userService;

    // Mapper converts decision entities into response DTOs.
    private final ClaimDecisionMapper claimDecisionMapper;

    /**
     * Records a final decision for an existing insurance claim.
     *
     * Saving the decision and updating the claim status occur in
     * the same transaction so both succeed or both roll back.
     *
     * @param claimNumber unique claim identifier
     * @param request decision details submitted by the adjuster
     * @return saved decision response
     */
    @Transactional
    public ClaimDecisionResponseDto createDecision(
            String claimNumber,
            CreateClaimDecisionRequestDto request) {

        // Step 1: Find the claim using its unique claim number.
        Claim claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() ->
                        new ClaimNotFoundException(claimNumber));

        // Step 2: Allow decisions only from eligible lifecycle statuses.
        ClaimStatus currentStatus = claim.getStatus();
        if (!DECISION_ELIGIBLE_STATUSES.contains(currentStatus)) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A decision can only be recorded when the claim status is "
                            + "UNDER_REVIEW or INVESTIGATION. Current status: "
                            + currentStatus
            );
        }

        // Step 3: Prevent duplicate final decisions for the same claim.
        if (claimDecisionRepository.existsByClaimId(claim.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A final decision already exists for claim: " + claimNumber
            );
        }

        // Step 4: Validate that the decision-maker is an active adjuster.
        User adjuster = userService.getActiveAdjuster(request.getDecidedBy());

        // Step 5: Map the decision outcome to the claim lifecycle status.
        ClaimStatus targetStatus = toClaimStatus(request.getDecision());

        // Step 6: Advance the claim status using the existing workflow rules.
        claimWorkflowService.updateClaimStatus(claimNumber, targetStatus);

        // Step 7: Persist the decision against the claim.
        ClaimDecision decision = ClaimDecision.builder()
                .claimId(claim.getId())
                .decision(request.getDecision())
                .reason(request.getReason())
                .decidedBy(adjuster.getId())
                .build();

        ClaimDecision savedDecision =
                claimDecisionRepository.save(decision);

        // Step 8: Return the saved decision as a response DTO.
        return claimDecisionMapper.toResponseDto(savedDecision);
    }

    /**
     * Retrieves the decision history for a claim,
     * ordered with the newest decision first.
     *
     * @param claimNumber unique claim identifier
     * @return list of decision response DTOs
     */
    @Transactional(readOnly = true)
    public List<ClaimDecisionResponseDto> getDecisionHistory(
            String claimNumber) {

        // Step 1: Verify that the claim exists.
        Claim claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() ->
                        new ClaimNotFoundException(claimNumber));

        // Step 2: Retrieve decisions newest-first and map them to DTOs.
        return claimDecisionRepository
                .findByClaimIdOrderByDecidedAtDesc(claim.getId())
                .stream()
                .map(claimDecisionMapper::toResponseDto)
                .toList();
    }

    /**
     * Converts a DecisionType into the matching ClaimStatus.
     *
     * @param decisionType recorded decision outcome
     * @return corresponding claim lifecycle status
     */
    private ClaimStatus toClaimStatus(DecisionType decisionType) {
        return switch (decisionType) {
            case APPROVED -> ClaimStatus.APPROVED;
            case REJECTED -> ClaimStatus.REJECTED;
        };
    }
}
