
package com.motorinsurance.claim.service;

import com.motorinsurance.claim.dto.ClaimRegistrationResponseDto;
import com.motorinsurance.claim.dto.ClaimResponseDto;
import com.motorinsurance.claim.dto.CreateClaimRequestDto;
import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.enums.ClaimStatus;
import com.motorinsurance.claim.exception.ClaimNotFoundException;
import com.motorinsurance.claim.mapper.ClaimMapper;
import com.motorinsurance.claim.repository.ClaimRepository;
import com.motorinsurance.policy.dto.PolicyValidationRequestDto;
import com.motorinsurance.policy.dto.PolicyValidationResponseDto;
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.exception.PolicyNotFoundException;
import com.motorinsurance.policy.repository.PolicyRepository;
import com.motorinsurance.policy.service.PolicyValidationService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ClaimService {

    private final ClaimRepository claimRepository;
    private final ClaimMapper claimMapper;
    private final PolicyRepository policyRepository;
    private final PolicyValidationService policyValidationService;

    // Retrieves an existing claim using its unique claim number.
    public ClaimResponseDto getClaimByNumber(String claimNumber) {

        Claim claim = claimRepository.findByClaimNumber(claimNumber)
                .orElseThrow(() -> new ClaimNotFoundException(claimNumber));

        return claimMapper.toResponseDto(claim);
    }

    // Registers a new First Notice of Loss (FNOL).
    @Transactional
    public ClaimRegistrationResponseDto registerClaim(CreateClaimRequestDto request) {

        // Step 1: Validate the policy and coverage details.
        PolicyValidationRequestDto validationRequest =
                PolicyValidationRequestDto.builder()
                        .policyNumber(request.getPolicyNumber())
                        .vehicleId(request.getVehicleId())
                        .accidentDate(request.getIncidentDate().toLocalDate())
                        .incidentType(request.getIncidentType())
                        .coverageType(request.getCoverageType())
                        .reportedLoss(request.getReportedLoss())
                        .build();

        PolicyValidationResponseDto validationResponse =
                policyValidationService.validatePolicy(validationRequest);

        // Step 2: Retrieve the policy to associate it with the claim.
        Policy policy = policyRepository.findByPolicyNumber(request.getPolicyNumber())
                .orElseThrow(() ->
                        new PolicyNotFoundException(request.getPolicyNumber()));

        // Step 3: Generate a unique claim number.
        String claimNumber = "CLM-"
                + LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE)
                + "-"
                + UUID.randomUUID().toString()
                .substring(0, 8)
                .toUpperCase();

        // Step 4: Build the new claim.
        Claim claim = Claim.builder()
                .claimNumber(claimNumber)
                .policyId(policy.getId())
                .incidentDate(request.getIncidentDate())
                .incidentLocation(request.getIncidentLocation())
                .incidentDescription(request.getIncidentDescription())
                .reportedLoss(request.getReportedLoss())
                .status(ClaimStatus.FNOL_RECEIVED)
                .build();

        // Step 5: Save the claim in the database.
        Claim savedClaim = claimRepository.save(claim);

        // Step 6: Return claim details and preliminary validation results.
        return ClaimRegistrationResponseDto.builder()
                .claim(claimMapper.toResponseDto(savedClaim))
                .policyValidation(validationResponse)
                .build();
    }
}
