
package com.motorinsurance.policy.service;

import com.motorinsurance.policy.dto.CoverageExclusionDto;
import com.motorinsurance.policy.dto.PolicyValidationRequestDto;
import com.motorinsurance.policy.dto.PolicyValidationResponseDto;
import com.motorinsurance.policy.entity.Coverage;
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.enums.PolicyValidationStatus;
import com.motorinsurance.policy.exception.PolicyNotFoundException;
import com.motorinsurance.policy.repository.CoverageRepository;
import com.motorinsurance.policy.repository.PolicyRepository;

import lombok.RequiredArgsConstructor;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import tools.jackson.core.JacksonException;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Implements preliminary insurance policy validation rules.
 *
 * Verifies policy status, insured vehicle, policy validity,
 * coverage availability, exclusions and financial limits.
 *
 * This service performs preliminary validation only.
 * Final claim decisions require authorized adjuster review.
 */
@Service
@RequiredArgsConstructor
public class PolicyValidationService {

    private final PolicyRepository policyRepository;
    private final CoverageRepository coverageRepository;
    private final ObjectMapper objectMapper;

    /**
     * Validates policy conditions for a reported accident.
     *
     * @param request policy and accident information
     * @return preliminary policy validation result
     */
    @Transactional(readOnly = true)
    public PolicyValidationResponseDto validatePolicy(
            PolicyValidationRequestDto request) {

        List<String> messages = new ArrayList<>();

        // Step 1: Retrieve the policy using its unique policy number.
        Policy policy = policyRepository
                .findByPolicyNumber(request.getPolicyNumber())
                .orElseThrow(() ->
                        new PolicyNotFoundException(request.getPolicyNumber()));

        // Step 2: Verify that the reported vehicle is insured.
        if (policy.getVehicleId() == null
                || !policy.getVehicleId().equals(request.getVehicleId())) {

            messages.add(
                    "Reported vehicle does not match the vehicle insured under this policy."
            );

            return buildResponse(
                    request, policy, null,
                    PolicyValidationStatus.NOT_ELIGIBLE,
                    BigDecimal.ZERO, messages
            );
        }

        messages.add("Reported vehicle matches the insured vehicle.");

        // Step 3: Validate the policy status.
        String policyStatus = policy.getStatus();

        if (policyStatus == null || policyStatus.isBlank()) {

            messages.add("Policy status is missing and requires verification.");

            return buildResponse(
                    request, policy, null,
                    PolicyValidationStatus.MANUAL_REVIEW_REQUIRED,
                    BigDecimal.ZERO, messages
            );
        }

        if (!"ACTIVE".equalsIgnoreCase(policyStatus)) {

            if ("EXPIRED".equalsIgnoreCase(policyStatus)
                    || "CANCELLED".equalsIgnoreCase(policyStatus)
                    || "SUSPENDED".equalsIgnoreCase(policyStatus)
                    || "INACTIVE".equalsIgnoreCase(policyStatus)) {

                messages.add(
                        "Policy status is " + policyStatus
                                + ". Coverage cannot proceed under this status."
                );

                return buildResponse(
                        request, policy, null,
                        PolicyValidationStatus.NOT_ELIGIBLE,
                        BigDecimal.ZERO, messages
                );
            }

            messages.add(
                    "Unrecognized policy status requires manual verification."
            );

            return buildResponse(
                    request, policy, null,
                    PolicyValidationStatus.MANUAL_REVIEW_REQUIRED,
                    BigDecimal.ZERO, messages
            );
        }

        messages.add("Policy status is ACTIVE.");

        // Step 4: Validate the accident date against policy validity.
        LocalDate accidentDate = request.getAccidentDate();

        if (policy.getStartDate() == null || policy.getEndDate() == null) {

            messages.add("Policy validity dates are incomplete.");

            return buildResponse(
                    request, policy, null,
                    PolicyValidationStatus.MANUAL_REVIEW_REQUIRED,
                    BigDecimal.ZERO, messages
            );
        }

        if (policy.getEndDate().isBefore(policy.getStartDate())) {

            messages.add("Policy validity dates are inconsistent.");

            return buildResponse(
                    request, policy, null,
                    PolicyValidationStatus.MANUAL_REVIEW_REQUIRED,
                    BigDecimal.ZERO, messages
            );
        }

        if (accidentDate.isBefore(policy.getStartDate())
                || accidentDate.isAfter(policy.getEndDate())) {

            messages.add(
                    "Accident date falls outside the policy validity period."
            );

            return buildResponse(
                    request, policy, null,
                    PolicyValidationStatus.NOT_ELIGIBLE,
                    BigDecimal.ZERO, messages
            );
        }

        messages.add("Policy is valid on the accident date.");

        // Step 5: Retrieve all coverages associated with the policy.
        List<Coverage> coverages =
                coverageRepository.findByPolicyId(policy.getId());

        // Find the requested coverage type.
        Coverage matchingCoverage = coverages.stream()
                .filter(coverage -> coverage.getCoverageType() != null)
                .filter(coverage -> coverage.getCoverageType()
                        .equalsIgnoreCase(request.getCoverageType()))
                .findFirst()
                .orElse(null);

        if (matchingCoverage == null) {

            messages.add(
                    "Requested coverage is not included in this policy."
            );

            return buildResponse(
                    request, policy, null,
                    PolicyValidationStatus.NOT_ELIGIBLE,
                    BigDecimal.ZERO, messages
            );
        }

        messages.add("Requested coverage is available under the policy.");

        // Step 6: Evaluate the policy's coverage exclusions.
        CoverageExclusionDto matchingExclusion;

        try {
            matchingExclusion = findMatchingExclusion(
                    matchingCoverage.getExclusionsJson(),
                    request.getIncidentType()
            );

        } catch (IllegalStateException exception) {

            messages.add(
                    "Coverage exclusions could not be verified. Manual review is required."
            );

            return buildResponse(
                    request, policy, matchingCoverage,
                    PolicyValidationStatus.MANUAL_REVIEW_REQUIRED,
                    BigDecimal.ZERO, messages
            );
        }

        if (matchingExclusion != null) {

            messages.add(
                    "Policy exclusion applies: "
                            + matchingExclusion.getDescription()
            );

            return buildResponse(
                    request, policy, matchingCoverage,
                    PolicyValidationStatus.NOT_ELIGIBLE,
                    BigDecimal.ZERO, messages
            );
        }

        messages.add("No matching coverage exclusion was identified.");

        // Step 7: Validate financial coverage information.
        BigDecimal coverageLimit = matchingCoverage.getLimitAmount();
        BigDecimal deductible = matchingCoverage.getDeductibleAmount();

        if (coverageLimit == null || deductible == null
                || coverageLimit.compareTo(BigDecimal.ZERO) <= 0
                || deductible.compareTo(BigDecimal.ZERO) < 0) {

            messages.add(
                    "Coverage limit or deductible is invalid or incomplete."
            );

            return buildResponse(
                    request, policy, matchingCoverage,
                    PolicyValidationStatus.MANUAL_REVIEW_REQUIRED,
                    BigDecimal.ZERO, messages
            );
        }

        // Step 8: Calculate the preliminary payable amount.
        BigDecimal coveredLoss = request.getReportedLoss()
                .min(coverageLimit);

        if (request.getReportedLoss().compareTo(coverageLimit) > 0) {

            messages.add(
                    "Reported loss exceeds the coverage limit. "
                            + "Calculation is capped at the coverage limit."
            );
        }

        BigDecimal estimatedPayable = coveredLoss
                .subtract(deductible)
                .max(BigDecimal.ZERO);

        messages.add("Deductible applied to the covered loss.");
        messages.add("Preliminary policy validation completed successfully.");
        messages.add(
                "Final claim eligibility and settlement require adjuster review."
        );

        return buildResponse(
                request, policy, matchingCoverage,
                PolicyValidationStatus.ELIGIBLE_FOR_REVIEW,
                estimatedPayable, messages
        );
    }

    /**
     * Finds an exclusion matching the reported incident type.
     *
     * @param exclusionsJson JSON containing policy exclusion rules
     * @param incidentType reported incident type
     * @return matching exclusion, or null if no exclusion applies
     */
    private CoverageExclusionDto findMatchingExclusion(
            String exclusionsJson,
            String incidentType) {

        // Empty exclusion data means there are no configured rules.
        if (exclusionsJson == null || exclusionsJson.isBlank()) {
            return null;
        }

        try {
            // Deserialize the JSON into structured exclusion objects.
            List<CoverageExclusionDto> exclusions = objectMapper.readValue(
                    exclusionsJson,
                    new TypeReference<List<CoverageExclusionDto>>() {}
            );

            // Find an exclusion containing the reported incident type.
            return exclusions.stream()
                    .filter(exclusion -> exclusion.getIncidentTypes() != null)
                    .filter(exclusion -> exclusion.getIncidentTypes().stream()
                            .anyMatch(type -> type != null
                                    && type.equalsIgnoreCase(incidentType)))
                    .findFirst()
                    .orElse(null);

        } catch (JacksonException exception) {

            // Invalid policy exclusion data must never be silently ignored.
            throw new IllegalStateException(
                    "Unable to parse policy coverage exclusions.",
                    exception
            );
        }
    }

    /**
     * Creates a consistent response for every validation outcome.
     */
    private PolicyValidationResponseDto buildResponse(
            PolicyValidationRequestDto request,
            Policy policy,
            Coverage coverage,
            PolicyValidationStatus validationStatus,
            BigDecimal estimatedPayable,
            List<String> messages) {

        return PolicyValidationResponseDto.builder()
                .policyNumber(policy.getPolicyNumber())
                .accidentDate(request.getAccidentDate())
                .coverageType(request.getCoverageType())
                .validationStatus(validationStatus)
                .policyStatus(policy.getStatus())
                .coverageLimit(
                        coverage != null ? coverage.getLimitAmount() : null)
                .deductibleAmount(
                        coverage != null ? coverage.getDeductibleAmount() : null)
                .reportedLoss(request.getReportedLoss())
                .estimatedPayableAmount(estimatedPayable)
                .validationMessages(messages)
                .build();
    }
}
