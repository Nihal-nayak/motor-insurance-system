package com.motorinsurance.policy.service;

import com.motorinsurance.policy.dto.QuoteRequestDto;
import com.motorinsurance.policy.dto.QuoteResponseDto;
import com.motorinsurance.policy.entity.Vehicle;
import com.motorinsurance.policy.exception.InvalidCoverageException;
import com.motorinsurance.policy.exception.VehicleNotFoundException;
import com.motorinsurance.policy.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class QuoteServiceTest {

    @Mock
    private VehicleRepository vehicleRepository;

    private VehicleService vehicleService;
    private PremiumCalculationService premiumCalculationService;
    private QuoteService quoteService;

    @BeforeEach
    void setUp() {
        vehicleService = new VehicleService(vehicleRepository);
        premiumCalculationService = new PremiumCalculationService();
        quoteService = new QuoteService(vehicleService, premiumCalculationService);

        lenient().when(vehicleRepository.findById(1L)).thenReturn(Optional.of(
                Vehicle.builder()
                        .id(1L)
                        .customerId(1L)
                        .registrationNumber("KA-01-AB-1234")
                        .make("Hyundai")
                        .model("i20")
                        .manufactureYear((short) 2024)
                        .build()
        ));
    }

    @Test
    @DisplayName("Scenario 1: Customer generates quote for own vehicle")
    void shouldGenerateQuoteForOwnVehicle() {
        // Customer 1 owns vehicle 1
        QuoteRequestDto request = QuoteRequestDto.builder()
                .vehicleId(1L)
                .coverageType("COMPREHENSIVE")
                .insuredDeclaredValue(BigDecimal.valueOf(850000.00))
                .build();

        QuoteResponseDto quote = quoteService.generateQuote(request, 1L);

        assertNotNull(quote);
        assertNotNull(quote.getQuoteId());
        assertTrue(quote.getQuoteId().startsWith("QTE-"));
        assertEquals(1L, quote.getCustomerId());
        assertEquals(1L, quote.getVehicleId());
        assertEquals("KA-01-AB-1234", quote.getVehicleRegistrationNumber());
        assertEquals("COMPREHENSIVE", quote.getCoverageType());
        assertEquals(BigDecimal.valueOf(850000.00).setScale(2, RoundingMode.HALF_UP), quote.getInsuredDeclaredValue());
        assertTrue(quote.getFinalPremium().compareTo(BigDecimal.ZERO) > 0);
        assertEquals("INR", quote.getCurrencyCode());
        assertNotNull(quote.getCreatedAt());
        assertNotNull(quote.getExpiresAt());
    }

    @Test
    @DisplayName("Scenario 2: Customer cannot generate quote for another customer's vehicle")
    void shouldRejectQuoteForAnotherCustomersVehicle() {
        // Vehicle 1 is owned by customer 1. Customer 2 attempts to generate quote.
        QuoteRequestDto request = QuoteRequestDto.builder()
                .vehicleId(1L)
                .coverageType("COMPREHENSIVE")
                .build();

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> quoteService.generateQuote(request, 2L)
        );

        assertTrue(exception.getMessage().contains("You do not own vehicle ID 1"));
    }

    @Test
    @DisplayName("Scenario 3: Invalid vehicle ID throws VehicleNotFoundException")
    void shouldRejectQuoteForInvalidVehicleId() {
        QuoteRequestDto nonExistentRequest = QuoteRequestDto.builder()
                .vehicleId(99999L)
                .coverageType("COMPREHENSIVE")
                .build();

        assertThrows(
                VehicleNotFoundException.class,
                () -> quoteService.generateQuote(nonExistentRequest, 1L)
        );

        QuoteRequestDto negativeIdRequest = QuoteRequestDto.builder()
                .vehicleId(-10L)
                .coverageType("COMPREHENSIVE")
                .build();

        assertThrows(
                VehicleNotFoundException.class,
                () -> quoteService.generateQuote(negativeIdRequest, 1L)
        );
    }

    @Test
    @DisplayName("Scenario 4: Invalid coverage selection throws InvalidCoverageException")
    void shouldRejectQuoteForInvalidCoverage() {
        QuoteRequestDto invalidCoverageRequest = QuoteRequestDto.builder()
                .vehicleId(1L)
                .coverageType("SPACE_WARFARE_COVER")
                .build();

        InvalidCoverageException exception = assertThrows(
                InvalidCoverageException.class,
                () -> quoteService.generateQuote(invalidCoverageRequest, 1L)
        );

        assertTrue(exception.getMessage().contains("Unsupported coverage type"));
    }

    @Test
    @DisplayName("Scenario 5: Premium is calculated by backend using verified formulas")
    void shouldEnsurePremiumIsCalculatedByBackend() {
        QuoteRequestDto request = QuoteRequestDto.builder()
                .vehicleId(1L)
                .coverageType("THIRD_PARTY")
                .build();

        QuoteResponseDto quote = quoteService.generateQuote(request, 1L);

        // Third party base = 2500.00, GST = 450.00, Total = 2950.00
        assertEquals(BigDecimal.valueOf(2500.00).setScale(2, RoundingMode.HALF_UP), quote.getBasePremium());
        assertEquals(BigDecimal.valueOf(450.00).setScale(2, RoundingMode.HALF_UP), quote.getGstAmount());
        assertEquals(BigDecimal.valueOf(2950.00).setScale(2, RoundingMode.HALF_UP), quote.getFinalPremium());
    }
}
