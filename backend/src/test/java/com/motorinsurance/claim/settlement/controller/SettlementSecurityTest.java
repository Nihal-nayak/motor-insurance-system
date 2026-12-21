package com.motorinsurance.claim.settlement.controller;

import com.motorinsurance.claim.security.ClaimAuthorizationService;
import com.motorinsurance.claim.settlement.dto.SettlementResponseDto;
import com.motorinsurance.claim.settlement.dto.SimulatePayoutRequestDto;
import com.motorinsurance.claim.settlement.enums.PaymentStatus;
import com.motorinsurance.claim.settlement.service.SettlementService;
import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Security and resource-level authorization tests for SettlementController.
 */
@ExtendWith(MockitoExtension.class)
class SettlementSecurityTest {

    @Mock
    private SettlementService settlementService;

    @Mock
    private ClaimAuthorizationService claimAuthorizationService;

    @InjectMocks
    private SettlementController settlementController;

    private SecurityUser assignedAdjuster;
    private SecurityUser otherAdjuster;
    private SecurityUser policyholderUser;
    private SettlementResponseDto settlementResponseDto;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        assignedAdjuster = new SecurityUser(User.builder().id(101L).email("adj1@test.com").role(UserRole.ADJUSTER).active(true).build());
        otherAdjuster = new SecurityUser(User.builder().id(202L).email("adj2@test.com").role(UserRole.ADJUSTER).active(true).build());
        policyholderUser = new SecurityUser(User.builder().id(10L).email("policyholder@test.com").role(UserRole.POLICYHOLDER).active(true).build());

        settlementResponseDto = SettlementResponseDto.builder()
                .id(1L)
                .claimId(5L)
                .approvedAmount(new BigDecimal("23000.00"))
                .currencyCode("INR")
                .paymentStatus(PaymentStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticateAs(SecurityUser user) {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);
    }

    @Test
    @DisplayName("Assigned adjuster can create settlement")
    void assignedAdjusterCanCreateSettlement() {
        authenticateAs(assignedAdjuster);

        when(settlementService.createSettlement("CLM-1001")).thenReturn(settlementResponseDto);

        ResponseEntity<SettlementResponseDto> response = settlementController.createSettlement("CLM-1001");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        verify(settlementService).createSettlement("CLM-1001");
    }

    @Test
    @DisplayName("Unassigned or unauthorized adjuster cannot create settlement")
    void unassignedAdjusterCannotCreateSettlement() {
        authenticateAs(otherAdjuster);

        when(settlementService.createSettlement("CLM-1001"))
                .thenThrow(new AccessDeniedException("Access denied: Claim CLM-1001 is assigned to another adjuster"));

        assertThrows(AccessDeniedException.class, () ->
                settlementController.createSettlement("CLM-1001")
        );
    }

    @Test
    @DisplayName("Policyholder can view own claim settlement")
    void policyholderCanViewOwnSettlement() {
        authenticateAs(policyholderUser);

        when(settlementService.getSettlement("CLM-1001")).thenReturn(settlementResponseDto);

        ResponseEntity<SettlementResponseDto> response = settlementController.getSettlement("CLM-1001");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        verify(settlementService).getSettlement("CLM-1001");
    }

    @Test
    @DisplayName("Policyholder cannot view another customer's settlement")
    void policyholderCannotViewAnotherCustomerSettlement() {
        authenticateAs(policyholderUser);

        when(settlementService.getSettlement("CLM-2002"))
                .thenThrow(new AccessDeniedException("Access denied: You do not own claim CLM-2002"));

        assertThrows(AccessDeniedException.class, () ->
                settlementController.getSettlement("CLM-2002")
        );
    }

    @Test
    @DisplayName("Assigned adjuster can trigger simulated payout")
    void assignedAdjusterCanSimulatePayout() {
        authenticateAs(assignedAdjuster);

        SimulatePayoutRequestDto request = SimulatePayoutRequestDto.builder()
                .simulateFailure(false)
                .build();

        SettlementResponseDto paidDto = SettlementResponseDto.builder()
                .id(1L)
                .claimId(5L)
                .approvedAmount(new BigDecimal("23000.00"))
                .paymentStatus(PaymentStatus.PAID)
                .paymentReference("PAY-SIM-12345678")
                .build();

        when(settlementService.simulatePayout(eq("CLM-1001"), any(SimulatePayoutRequestDto.class)))
                .thenReturn(paidDto);

        ResponseEntity<SettlementResponseDto> response =
                settlementController.simulatePayout("CLM-1001", request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertEquals(PaymentStatus.PAID, response.getBody().getPaymentStatus());
        verify(settlementService).simulatePayout(eq("CLM-1001"), eq(request));
    }

    @Test
    @DisplayName("Unassigned adjuster cannot simulate payout")
    void unassignedAdjusterCannotSimulatePayout() {
        authenticateAs(otherAdjuster);

        SimulatePayoutRequestDto request = SimulatePayoutRequestDto.builder()
                .simulateFailure(false)
                .build();

        when(settlementService.simulatePayout(eq("CLM-1001"), any(SimulatePayoutRequestDto.class)))
                .thenThrow(new AccessDeniedException("Access denied: Claim CLM-1001 is assigned to another adjuster"));

        assertThrows(AccessDeniedException.class, () ->
                settlementController.simulatePayout("CLM-1001", request)
        );
    }
}
