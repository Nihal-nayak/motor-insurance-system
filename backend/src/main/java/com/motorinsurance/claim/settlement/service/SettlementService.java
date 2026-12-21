package com.motorinsurance.claim.settlement.service;

import com.motorinsurance.audit.service.AuditLogService;
import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.enums.ClaimStatus;
import com.motorinsurance.claim.repository.ClaimRepository;
import com.motorinsurance.claim.security.ClaimAuthorizationService;
import com.motorinsurance.claim.service.ClaimWorkflowService;
import com.motorinsurance.claim.settlement.dto.SettlementResponseDto;
import com.motorinsurance.claim.settlement.dto.SimulatePayoutRequestDto;
import com.motorinsurance.claim.settlement.entity.Settlement;
import com.motorinsurance.claim.settlement.enums.PaymentStatus;
import com.motorinsurance.claim.settlement.mapper.SettlementMapper;
import com.motorinsurance.claim.settlement.repository.SettlementRepository;
import com.motorinsurance.policy.entity.Coverage;
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.exception.PolicyNotFoundException;
import com.motorinsurance.policy.repository.CoverageRepository;
import com.motorinsurance.policy.repository.PolicyRepository;
import com.motorinsurance.security.SecurityUtils;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Calculates one settlement per approved claim and simulates payout.
 *
 * The payable amount is always recalculated from the policy coverage,
 * deductible, reported loss, and amounts already reserved on that coverage.
 */
@Service
@RequiredArgsConstructor
public class SettlementService {

    private final ClaimRepository claimRepository;
    private final ClaimWorkflowService claimWorkflowService;
    private final ClaimAuthorizationService claimAuthorizationService;
    private final PolicyRepository policyRepository;
    private final CoverageRepository coverageRepository;
    private final SettlementRepository settlementRepository;
    private final SettlementMapper settlementMapper;
    private final AuditLogService auditLogService;

    /**
     * Creates the settlement for an approved claim and moves it to
     * SETTLEMENT_PENDING.
     *
     * @param claimNumber unique claim identifier
     * @return calculated settlement
     */
    @Transactional
    public SettlementResponseDto createSettlement(String claimNumber) {
        Claim claim = claimAuthorizationService.verifyCanManageClaim(claimNumber);

        if (claim.getStatus() != ClaimStatus.APPROVED) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "A settlement can only be created for an APPROVED claim"
            );
        }

        if (settlementRepository.existsByClaimId(claim.getId())) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "A settlement already exists for claim " + claimNumber
            );
        }

        Policy policy = policyRepository.findById(claim.getPolicyId())
                .orElseThrow(() -> new PolicyNotFoundException(
                        "Policy ID " + claim.getPolicyId()
                ));

        Coverage coverage = resolveApplicableCoverage(policy.getId());
        BigDecimal approvedAmount = calculateApprovedAmount(claim, policy.getId(), coverage);

        Settlement settlement = Settlement.builder()
                .claimId(claim.getId())
                .approvedAmount(approvedAmount)
                .currencyCode(policy.getCurrencyCode())
                .paymentStatus(PaymentStatus.PENDING)
                .build();

        Settlement saved = settlementRepository.save(settlement);
        claimWorkflowService.updateClaimStatus(
                claimNumber,
                ClaimStatus.SETTLEMENT_PENDING
        );

        auditLogService.record(
                SecurityUtils.getCurrentUserId(),
                claim.getId(),
                "SETTLEMENT_CREATED",
                "{\"claimNumber\":\"" + claimNumber
                        + "\",\"approvedAmount\":" + approvedAmount.toPlainString() + "}"
        );

        return settlementMapper.toResponseDto(saved);
    }

    /**
     * Returns the settlement when the caller may view the claim.
     *
     * @param claimNumber unique claim identifier
     * @return settlement metadata
     */
    @Transactional(readOnly = true)
    public SettlementResponseDto getSettlement(String claimNumber) {
        Claim claim = claimAuthorizationService.verifyCanAccessClaim(claimNumber);

        Settlement settlement = settlementRepository.findByClaimId(claim.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Settlement not found for claim " + claimNumber
                ));

        return settlementMapper.toResponseDto(settlement);
    }

    /**
     * Simulates a payout. A failed simulation records FAILED and leaves
     * the claim in SETTLEMENT_PENDING.
     *
     * @param claimNumber unique claim identifier
     * @param request failure flag only; the amount is ignored if supplied elsewhere
     * @return updated settlement
     */
    @Transactional
    public SettlementResponseDto simulatePayout(
            String claimNumber,
            SimulatePayoutRequestDto request) {

        Claim claim = claimAuthorizationService.verifyCanManageClaim(claimNumber);
        Settlement settlement = settlementRepository.findByClaimId(claim.getId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "Settlement not found for claim " + claimNumber
                ));

        if (settlement.getPaymentStatus() == PaymentStatus.PAID) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Settlement has already been paid"
            );
        }

        if (claim.getStatus() != ClaimStatus.SETTLEMENT_PENDING) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Payout is only allowed while the claim is SETTLEMENT_PENDING"
            );
        }

        String reference = "PAY-SIM-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        settlement.setPaymentReference(reference);

        if (Boolean.TRUE.equals(request.getSimulateFailure())) {
            settlement.setPaymentStatus(PaymentStatus.FAILED);
            settlement.setPaidAt(null);
            Settlement failed = settlementRepository.save(settlement);

            auditLogService.record(
                    SecurityUtils.getCurrentUserId(),
                    claim.getId(),
                    "PAYOUT_FAILED",
                    "{\"claimNumber\":\"" + claimNumber
                            + "\",\"paymentReference\":\"" + reference + "\"}"
            );

            return settlementMapper.toResponseDto(failed);
        }

        settlement.setPaymentStatus(PaymentStatus.PAID);
        settlement.setPaidAt(LocalDateTime.now());
        Settlement paid = settlementRepository.save(settlement);

        claimWorkflowService.updateClaimStatus(claimNumber, ClaimStatus.SETTLED);

        auditLogService.record(
                SecurityUtils.getCurrentUserId(),
                claim.getId(),
                "PAYOUT_SUCCEEDED",
                "{\"claimNumber\":\"" + claimNumber
                        + "\",\"paymentReference\":\"" + reference + "\"}"
        );

        return settlementMapper.toResponseDto(paid);
    }

    /**
     * Uses the policy's only coverage.
     *
     * A claim does not store the coverage type selected at FNOL, so a policy
     * with more than one coverage cannot be settled without guessing.
     */
    private Coverage resolveApplicableCoverage(Long policyId) {
        List<Coverage> coverages = coverageRepository.findByPolicyId(policyId);

        if (coverages.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The policy has no coverage that can be used for settlement"
            );
        }

        if (coverages.size() > 1) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Settlement cannot choose a coverage because this policy has more than one "
                            + "and the claim does not record which coverage was claimed"
            );
        }

        return coverages.get(0);
    }

    /**
     * Payable amount is the lesser of the reported loss and the unused
     * coverage limit, after the deductible. Zero and negative results
     * are rejected.
     */
    private BigDecimal calculateApprovedAmount(
            Claim claim,
            Long policyId,
            Coverage coverage) {

        if (claim.getReportedLoss() == null
                || coverage.getLimitAmount() == null
                || coverage.getDeductibleAmount() == null
                || coverage.getLimitAmount().compareTo(BigDecimal.ZERO) <= 0
                || coverage.getDeductibleAmount().compareTo(BigDecimal.ZERO) < 0
                || claim.getReportedLoss().compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Coverage limit, deductible, or reported loss is incomplete"
            );
        }

        BigDecimal remainingLimit = coverage.getLimitAmount()
                .subtract(reservedAmount(policyId))
                .setScale(2, RoundingMode.HALF_UP);

        if (remainingLimit.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The coverage limit has already been used"
            );
        }

        BigDecimal coveredLoss = claim.getReportedLoss().min(remainingLimit);
        BigDecimal payable = coveredLoss
                .subtract(coverage.getDeductibleAmount())
                .setScale(2, RoundingMode.HALF_UP);

        if (payable.compareTo(BigDecimal.ZERO) <= 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "The deductible leaves no payable settlement amount"
            );
        }

        if (payable.compareTo(remainingLimit) > 0
                || payable.compareTo(claim.getReportedLoss()) > 0) {
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Calculated settlement exceeds the remaining coverage or reported loss"
            );
        }

        return payable;
    }

    /**
     * Amounts already reserved by non-failed settlements on this policy.
     */
    private BigDecimal reservedAmount(Long policyId) {
        List<Long> claimIds = claimRepository.findByPolicyId(policyId).stream()
                .map(Claim::getId)
                .toList();

        if (claimIds.isEmpty()) {
            return BigDecimal.ZERO.setScale(2, RoundingMode.HALF_UP);
        }

        return settlementRepository.findByClaimIdIn(claimIds).stream()
                .filter(settlement -> settlement.getPaymentStatus() != PaymentStatus.FAILED)
                .map(Settlement::getApprovedAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }
}
