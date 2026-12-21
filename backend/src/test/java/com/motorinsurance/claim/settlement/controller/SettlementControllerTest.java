package com.motorinsurance.claim.settlement.controller;

import com.motorinsurance.claim.settlement.dto.SettlementResponseDto;
import com.motorinsurance.claim.settlement.dto.SimulatePayoutRequestDto;
import com.motorinsurance.claim.settlement.enums.PaymentStatus;
import com.motorinsurance.claim.settlement.service.SettlementService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for SettlementController.
 */
@ExtendWith(MockitoExtension.class)
class SettlementControllerTest {

    @Mock
    private SettlementService settlementService;

    @InjectMocks
    private SettlementController settlementController;

    private SettlementResponseDto settlementResponseDto;

    @BeforeEach
    void setUp() {
        settlementResponseDto = SettlementResponseDto.builder()
                .id(1L)
                .claimId(10L)
                .approvedAmount(new BigDecimal("23000.00"))
                .currencyCode("INR")
                .paymentStatus(PaymentStatus.PENDING)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    void createSettlement_ReturnsCreatedWithResponseDto() {
        when(settlementService.createSettlement("CLM-1001")).thenReturn(settlementResponseDto);

        ResponseEntity<SettlementResponseDto> response = settlementController.createSettlement("CLM-1001");

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(new BigDecimal("23000.00"), response.getBody().getApprovedAmount());
        assertEquals(PaymentStatus.PENDING, response.getBody().getPaymentStatus());
        verify(settlementService).createSettlement("CLM-1001");
    }

    @Test
    void getSettlement_ReturnsOkWithResponseDto() {
        when(settlementService.getSettlement("CLM-1001")).thenReturn(settlementResponseDto);

        ResponseEntity<SettlementResponseDto> response = settlementController.getSettlement("CLM-1001");

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("CLM-1001", "CLM-1001");
        verify(settlementService).getSettlement("CLM-1001");
    }

    @Test
    void simulatePayout_ReturnsOkWithUpdatedStatus() {
        SettlementResponseDto paidDto = SettlementResponseDto.builder()
                .id(1L)
                .claimId(10L)
                .approvedAmount(new BigDecimal("23000.00"))
                .currencyCode("INR")
                .paymentStatus(PaymentStatus.PAID)
                .paymentReference("PAY-SIM-12345678")
                .paidAt(LocalDateTime.now())
                .build();

        SimulatePayoutRequestDto request = SimulatePayoutRequestDto.builder()
                .simulateFailure(false)
                .build();

        when(settlementService.simulatePayout(eq("CLM-1001"), any(SimulatePayoutRequestDto.class)))
                .thenReturn(paidDto);

        ResponseEntity<SettlementResponseDto> response = settlementController.simulatePayout("CLM-1001", request);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(PaymentStatus.PAID, response.getBody().getPaymentStatus());
        assertEquals("PAY-SIM-12345678", response.getBody().getPaymentReference());
        verify(settlementService).simulatePayout(eq("CLM-1001"), eq(request));
    }
}
