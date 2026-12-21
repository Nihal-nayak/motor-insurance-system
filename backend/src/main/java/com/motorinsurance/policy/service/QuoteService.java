package com.motorinsurance.policy.service;

import com.motorinsurance.policy.dto.QuoteRequestDto;
import com.motorinsurance.policy.dto.QuoteResponseDto;
import com.motorinsurance.policy.dto.VehicleResponseDto;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * Service coordinating insurance quote generation.
 *
 * Validates vehicle ownership and coverage selection, then invokes
 * the backend premium calculation engine.
 */
@Service
@RequiredArgsConstructor
public class QuoteService {

    private final VehicleService vehicleService;
    private final PremiumCalculationService premiumCalculationService;

    /**
     * Generates an insurance quote for the authenticated policyholder.
     *
     * @param request quote request payload
     * @param customerId ID of the authenticated policyholder
     * @return QuoteResponseDto containing itemized pricing and terms
     */
    public QuoteResponseDto generateQuote(QuoteRequestDto request, Long customerId) {
        // Step 1: Verify vehicle exists and is owned by the authenticated customer
        VehicleResponseDto vehicle = vehicleService.getVehicleForCustomer(
                request.getVehicleId(), customerId
        );

        // Step 2: Calculate premium strictly on the backend
        return premiumCalculationService.calculateQuote(
                vehicle,
                request.getCoverageType(),
                request.getInsuredDeclaredValue()
        );
    }
}
