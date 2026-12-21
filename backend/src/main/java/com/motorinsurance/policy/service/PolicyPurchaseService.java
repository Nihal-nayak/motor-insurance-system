package com.motorinsurance.policy.service;

import com.motorinsurance.policy.dto.PolicyPurchaseRequestDto;
import com.motorinsurance.policy.dto.PolicyPurchaseResponseDto;
import com.motorinsurance.policy.dto.PolicyResponseDto;
import com.motorinsurance.policy.dto.QuoteResponseDto;
import com.motorinsurance.policy.dto.VehicleResponseDto;
import com.motorinsurance.policy.entity.Coverage;
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.exception.DuplicatePolicyException;
import com.motorinsurance.policy.exception.PaymentFailedException;
import com.motorinsurance.policy.mapper.CoverageMapper;
import com.motorinsurance.policy.mapper.PolicyMapper;
import com.motorinsurance.policy.repository.CoverageRepository;
import com.motorinsurance.policy.repository.PolicyRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Service orchestrating policy purchase, simulated payment verification,
 * and policy issuance.
 *
 * Rules:
 * 1. Customer must own the vehicle.
 * 2. An active policy must not already exist for the vehicle.
 * 3. Premiums are strictly recalculated on the backend.
 * 4. Payment is simulated; no card details or real bank transactions are involved.
 * 5. If simulated payment fails, no policy is issued.
 * 6. Policy and coverage are saved transactionally.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class PolicyPurchaseService {

    private final VehicleService vehicleService;
    private final PremiumCalculationService premiumCalculationService;
    private final PolicyRepository policyRepository;
    private final CoverageRepository coverageRepository;
    private final PolicyMapper policyMapper;
    private final CoverageMapper coverageMapper;

    private static final String DEFAULT_EXCLUSIONS_JSON =
            "[{\"code\":\"EXCL-01\",\"description\":\"Driving under the influence of alcohol or narcotics\",\"incidentTypes\":[\"DRUNK_DRIVING\"]}," +
            "{\"code\":\"EXCL-02\",\"description\":\"Speed testing or racing contest\",\"incidentTypes\":[\"RACING\"]}]";

    /**
     * Executes the purchase workflow:
     * 1. Validates vehicle ownership.
     * 2. Checks for existing active policies for the vehicle.
     * 3. Recalculates premium strictly on the backend.
     * 4. Simulates payment authorization.
     * 5. Issues policy and coverage records transactionally.
     *
     * @param request purchase details
     * @param customerId ID of the authenticated policyholder
     * @return PolicyPurchaseResponseDto
     */
    @Transactional
    public PolicyPurchaseResponseDto purchasePolicy(
            PolicyPurchaseRequestDto request, Long customerId) {

        // 1. Verify customer owns the vehicle
        VehicleResponseDto vehicle = vehicleService.getVehicleForCustomer(
                request.getVehicleId(), customerId
        );

        // 2. Prevent duplicate active policy issuance for the same vehicle
        Optional<Policy> existingPolicy = policyRepository.findByVehicleIdAndStatus(
                request.getVehicleId(), "ACTIVE"
        );
        if (existingPolicy.isPresent()) {
            String existingPolicyNumber = existingPolicy.get().getPolicyNumber();
            log.warn("Duplicate policy rejected: Vehicle {} already has active policy {}",
                    request.getVehicleId(), existingPolicyNumber);
            throw new DuplicatePolicyException(
                    "An active policy (" + existingPolicyNumber
                            + ") already exists for vehicle ID " + request.getVehicleId()
            );
        }

        // 3. Recalculate premium on backend (never trusting frontend amounts)
        QuoteResponseDto quote = premiumCalculationService.calculateQuote(
                vehicle,
                request.getCoverageType(),
                request.getInsuredDeclaredValue()
        );

        // 4. Simulate payment execution
        if (Boolean.TRUE.equals(request.getSimulatePaymentFailure())) {
            log.warn("Simulated payment failed for customer {} vehicle {}", customerId, request.getVehicleId());
            throw new PaymentFailedException(
                    "Simulated payment failed: Card or bank authorization was declined by issuer."
            );
        }

        String transactionRef = "TXN-SIM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        LocalDateTime paymentTime = LocalDateTime.now();

        // 5. Create and persist Policy entity
        String policyNumber = "POL-" + LocalDate.now().getYear() + "-"
                + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        Policy policy = Policy.builder()
                .policyNumber(policyNumber)
                .customerId(customerId)
                .vehicleId(vehicle.getVehicleId())
                .startDate(LocalDate.now())
                .endDate(LocalDate.now().plusYears(1))
                .status("ACTIVE")
                .currencyCode(quote.getCurrencyCode())
                .build();

        Policy savedPolicy = policyRepository.save(policy);

        // 6. Create and persist Coverage entity
        Coverage coverage = Coverage.builder()
                .policyId(savedPolicy.getId())
                .coverageType(quote.getCoverageType())
                .limitAmount(quote.getCoverageLimit())
                .deductibleAmount(quote.getDeductibleAmount())
                .exclusionsJson(DEFAULT_EXCLUSIONS_JSON)
                .build();

        Coverage savedCoverage = coverageRepository.save(coverage);

        log.info("Policy issued successfully: policyNumber={}, customerId={}, vehicleId={}, amountPaid={}",
                savedPolicy.getPolicyNumber(), customerId, vehicle.getVehicleId(), quote.getFinalPremium());

        // 7. Format response with enriched coverage details
        PolicyResponseDto policyResponse = policyMapper.toResponseDto(savedPolicy);
        policyResponse.setCoverages(List.of(coverageMapper.toResponseDto(savedCoverage)));

        return PolicyPurchaseResponseDto.builder()
                .paymentStatus("SUCCESS")
                .transactionReference(transactionRef)
                .amountPaid(quote.getFinalPremium())
                .currencyCode(quote.getCurrencyCode())
                .paymentTimestamp(paymentTime)
                .policy(policyResponse)
                .message("Insurance policy issued successfully.")
                .build();
    }
}
