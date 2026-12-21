package com.motorinsurance.policy.controller;

import com.motorinsurance.customer.entity.Customer;
import com.motorinsurance.customer.repository.CustomerRepository;
import com.motorinsurance.policy.dto.PolicyPurchaseRequestDto;
import com.motorinsurance.policy.dto.PolicyPurchaseResponseDto;
import com.motorinsurance.policy.dto.QuoteRequestDto;
import com.motorinsurance.policy.dto.QuoteResponseDto;
import com.motorinsurance.policy.service.PolicyPurchaseService;
import com.motorinsurance.policy.service.QuoteService;
import com.motorinsurance.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Controller exposing endpoints for insurance quote generation and policy purchase.
 */
@RestController
@RequestMapping("/api/quotes")
@RequiredArgsConstructor
public class QuoteController {

    private final QuoteService quoteService;
    private final PolicyPurchaseService policyPurchaseService;
    private final CustomerRepository customerRepository;

    /**
     * Generates an insurance quote for a customer's registered vehicle.
     * Follows the ownership chain: User ID -> Customer.user_id -> Customer.id.
     *
     * Example: POST /api/quotes
     *
     * @param request quote request parameters
     * @return QuoteResponseDto with pricing and coverage details
     */
    @PostMapping
    @PreAuthorize("hasRole('POLICYHOLDER')")
    public ResponseEntity<QuoteResponseDto> generateQuote(
            @Valid @RequestBody QuoteRequestDto request) {

        Long userId = SecurityUtils.getCurrentUserId();
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("Access denied: No customer profile found for user ID " + userId));
        QuoteResponseDto quote = quoteService.generateQuote(request, customer.getId());
        return ResponseEntity.ok(quote);
    }

    /**
     * Purchases an insurance policy through simulated payment.
     *
     * Example: POST /api/quotes/purchase
     *
     * @param request purchase request parameters
     * @return PolicyPurchaseResponseDto with issued policy and payment reference
     */
    @PostMapping("/purchase")
    @PreAuthorize("hasRole('POLICYHOLDER')")
    public ResponseEntity<PolicyPurchaseResponseDto> purchasePolicy(
            @Valid @RequestBody PolicyPurchaseRequestDto request) {

        Long userId = SecurityUtils.getCurrentUserId();
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("Access denied: No customer profile found for user ID " + userId));
        PolicyPurchaseResponseDto response = policyPurchaseService.purchasePolicy(request, customer.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
