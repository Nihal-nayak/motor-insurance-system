package com.motorinsurance.claim.settlement.controller;

import com.motorinsurance.claim.settlement.dto.SettlementResponseDto;
import com.motorinsurance.claim.settlement.dto.SimulatePayoutRequestDto;
import com.motorinsurance.claim.settlement.service.SettlementService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Settlement calculation and simulated payout for an approved claim.
 */
@RestController
@RequestMapping("/api/claims/{claimNumber}/settlement")
@RequiredArgsConstructor
public class SettlementController {

    private final SettlementService settlementService;

    /**
     * Calculates and stores the settlement. The amount is not accepted
     * from the client.
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('ADJUSTER', 'ADMIN')")
    public ResponseEntity<SettlementResponseDto> createSettlement(
            @PathVariable String claimNumber) {

        return ResponseEntity.status(HttpStatus.CREATED)
                .body(settlementService.createSettlement(claimNumber));
    }

    /**
     * Returns the settlement to the claim owner, assigned adjuster, or admin.
     */
    @GetMapping
    @PreAuthorize("hasAnyRole('POLICYHOLDER', 'ADJUSTER', 'ADMIN')")
    public ResponseEntity<SettlementResponseDto> getSettlement(
            @PathVariable String claimNumber) {

        return ResponseEntity.ok(settlementService.getSettlement(claimNumber));
    }

    /**
     * Simulates a successful or failed payout.
     */
    @PostMapping("/payment")
    @PreAuthorize("hasAnyRole('ADJUSTER', 'ADMIN')")
    public ResponseEntity<SettlementResponseDto> simulatePayout(
            @PathVariable String claimNumber,
            @Valid @RequestBody SimulatePayoutRequestDto request) {

        return ResponseEntity.ok(
                settlementService.simulatePayout(claimNumber, request)
        );
    }
}
