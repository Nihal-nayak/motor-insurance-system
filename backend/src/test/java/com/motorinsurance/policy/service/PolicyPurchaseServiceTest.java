package com.motorinsurance.policy.service;

import com.motorinsurance.policy.dto.CoverageResponseDto;
import com.motorinsurance.policy.dto.PolicyPurchaseRequestDto;
import com.motorinsurance.policy.dto.PolicyPurchaseResponseDto;
import com.motorinsurance.policy.dto.PolicyResponseDto;
import com.motorinsurance.policy.entity.Coverage;
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.entity.Vehicle;
import com.motorinsurance.policy.exception.DuplicatePolicyException;
import com.motorinsurance.policy.exception.PaymentFailedException;
import com.motorinsurance.policy.mapper.CoverageMapper;
import com.motorinsurance.policy.mapper.PolicyMapper;
import com.motorinsurance.policy.repository.CoverageRepository;
import com.motorinsurance.policy.repository.PolicyRepository;
import com.motorinsurance.policy.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PolicyPurchaseServiceTest {

    @Mock
    private VehicleRepository vehicleRepository;

    private VehicleService vehicleService;
    private PremiumCalculationService premiumCalculationService;

    @Mock
    private PolicyRepository policyRepository;

    @Mock
    private CoverageRepository coverageRepository;

    @Mock
    private PolicyMapper policyMapper;

    @Mock
    private CoverageMapper coverageMapper;

    private PolicyPurchaseService policyPurchaseService;

    @BeforeEach
    void setUp() {
        vehicleService = new VehicleService(vehicleRepository);
        premiumCalculationService = new PremiumCalculationService();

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

        policyPurchaseService = new PolicyPurchaseService(
                vehicleService,
                premiumCalculationService,
                policyRepository,
                coverageRepository,
                policyMapper,
                coverageMapper
        );
    }

    @Test
    @DisplayName("Scenario 6: Modified frontend premium cannot manipulate purchase price")
    void shouldIgnoreClientSuppliedTamperedPremium() {
        // Customer 1 owns vehicle 1 (default IDV = 850,000)
        // Client attempts to pay 1.00 INR instead of real premium
        PolicyPurchaseRequestDto request = PolicyPurchaseRequestDto.builder()
                .vehicleId(1L)
                .coverageType("COMPREHENSIVE")
                .insuredDeclaredValue(BigDecimal.valueOf(850000.00))
                .clientSuppliedPremium(BigDecimal.valueOf(1.00)) // Tampered amount
                .simulatePaymentFailure(false)
                .build();

        when(policyRepository.findByVehicleIdAndStatus(1L, "ACTIVE")).thenReturn(Optional.empty());

        Policy savedPolicy = Policy.builder()
                .id(1001L)
                .policyNumber("POL-2026-TEST1")
                .customerId(1L)
                .vehicleId(1L)
                .status("ACTIVE")
                .startDate(LocalDate.now())
                .endDate(LocalDate.now().plusYears(1))
                .currencyCode("INR")
                .build();

        Coverage savedCoverage = Coverage.builder()
                .id(2001L)
                .policyId(1001L)
                .coverageType("COMPREHENSIVE")
                .limitAmount(BigDecimal.valueOf(850000.00))
                .deductibleAmount(BigDecimal.valueOf(2000.00))
                .build();

        when(policyRepository.save(any(Policy.class))).thenReturn(savedPolicy);
        when(coverageRepository.save(any(Coverage.class))).thenReturn(savedCoverage);

        when(policyMapper.toResponseDto(savedPolicy)).thenReturn(
                PolicyResponseDto.builder()
                        .id(1001L)
                        .policyNumber("POL-2026-TEST1")
                        .customerId(1L)
                        .vehicleId(1L)
                        .status("ACTIVE")
                        .build()
        );

        when(coverageMapper.toResponseDto(savedCoverage)).thenReturn(
                CoverageResponseDto.builder()
                        .id(2001L)
                        .policyId(1001L)
                        .coverageType("COMPREHENSIVE")
                        .build()
        );

        PolicyPurchaseResponseDto response = policyPurchaseService.purchasePolicy(request, 1L);

        // Verification: The amountPaid must NOT be 1.00 INR; it must match the backend-calculated figure!
        assertNotEquals(BigDecimal.valueOf(1.00), response.getAmountPaid());
        assertTrue(response.getAmountPaid().compareTo(BigDecimal.valueOf(10000.00)) > 0);
        assertEquals("SUCCESS", response.getPaymentStatus());
        assertNotNull(response.getTransactionReference());
        assertTrue(response.getTransactionReference().startsWith("TXN-SIM-"));
    }

    @Test
    @DisplayName("Scenario 7: Successful simulated payment issues policy and coverage")
    void shouldSuccessfullyPurchasePolicyAndIssueCoverage() {
        PolicyPurchaseRequestDto request = PolicyPurchaseRequestDto.builder()
                .vehicleId(1L)
                .coverageType("THIRD_PARTY")
                .simulatePaymentFailure(false)
                .build();

        when(policyRepository.findByVehicleIdAndStatus(1L, "ACTIVE")).thenReturn(Optional.empty());

        Policy savedPolicy = Policy.builder()
                .id(1002L)
                .policyNumber("POL-2026-TP100")
                .customerId(1L)
                .vehicleId(1L)
                .status("ACTIVE")
                .startDate(LocalDate.now())
                .endDate(LocalDate.now().plusYears(1))
                .currencyCode("INR")
                .build();

        Coverage savedCoverage = Coverage.builder()
                .id(2002L)
                .policyId(1002L)
                .coverageType("THIRD_PARTY")
                .limitAmount(BigDecimal.valueOf(1500000.00))
                .deductibleAmount(BigDecimal.valueOf(1000.00))
                .build();

        when(policyRepository.save(any(Policy.class))).thenReturn(savedPolicy);
        when(coverageRepository.save(any(Coverage.class))).thenReturn(savedCoverage);

        when(policyMapper.toResponseDto(savedPolicy)).thenReturn(
                PolicyResponseDto.builder()
                        .id(1002L)
                        .policyNumber("POL-2026-TP100")
                        .status("ACTIVE")
                        .build()
        );

        when(coverageMapper.toResponseDto(savedCoverage)).thenReturn(
                CoverageResponseDto.builder()
                        .id(2002L)
                        .coverageType("THIRD_PARTY")
                        .build()
        );

        PolicyPurchaseResponseDto response = policyPurchaseService.purchasePolicy(request, 1L);

        assertEquals("SUCCESS", response.getPaymentStatus());
        assertEquals(BigDecimal.valueOf(2950.00).setScale(2, RoundingMode.HALF_UP), response.getAmountPaid());
        assertNotNull(response.getPolicy());
        assertEquals("ACTIVE", response.getPolicy().getStatus());
        assertEquals(1, response.getPolicy().getCoverages().size());

        // Verify policy saved with ACTIVE status and 1 year duration
        ArgumentCaptor<Policy> policyCaptor = ArgumentCaptor.forClass(Policy.class);
        verify(policyRepository).save(policyCaptor.capture());
        Policy capturedPolicy = policyCaptor.getValue();
        assertEquals("ACTIVE", capturedPolicy.getStatus());
        assertEquals(LocalDate.now(), capturedPolicy.getStartDate());
        assertEquals(LocalDate.now().plusYears(1), capturedPolicy.getEndDate());
        assertEquals("INR", capturedPolicy.getCurrencyCode());

        // Verify coverage saved
        ArgumentCaptor<Coverage> coverageCaptor = ArgumentCaptor.forClass(Coverage.class);
        verify(coverageRepository).save(coverageCaptor.capture());
        Coverage capturedCoverage = coverageCaptor.getValue();
        assertEquals("THIRD_PARTY", capturedCoverage.getCoverageType());
        assertEquals(BigDecimal.valueOf(1500000.00).setScale(2, RoundingMode.HALF_UP), capturedCoverage.getLimitAmount());
    }

    @Test
    @DisplayName("Scenario 8: Failed simulated payment does not issue policy")
    void shouldNotIssuePolicyWhenSimulatedPaymentFails() {
        PolicyPurchaseRequestDto request = PolicyPurchaseRequestDto.builder()
                .vehicleId(1L)
                .coverageType("COMPREHENSIVE")
                .simulatePaymentFailure(true) // Simulate decline
                .build();

        when(policyRepository.findByVehicleIdAndStatus(1L, "ACTIVE")).thenReturn(Optional.empty());

        PaymentFailedException exception = assertThrows(
                PaymentFailedException.class,
                () -> policyPurchaseService.purchasePolicy(request, 1L)
        );

        assertTrue(exception.getMessage().contains("Simulated payment failed"));

        // Crucial requirement: No policy or coverage must be saved
        verify(policyRepository, never()).save(any(Policy.class));
        verify(coverageRepository, never()).save(any(Coverage.class));
    }

    @Test
    @DisplayName("Scenario 9: Duplicate purchase does not create duplicate policy")
    void shouldRejectDuplicatePurchaseWhenActivePolicyExists() {
        Policy existingActivePolicy = Policy.builder()
                .id(99L)
                .policyNumber("POL-ACTIVE-EXISTING")
                .vehicleId(1L)
                .status("ACTIVE")
                .build();

        when(policyRepository.findByVehicleIdAndStatus(1L, "ACTIVE"))
                .thenReturn(Optional.of(existingActivePolicy));

        PolicyPurchaseRequestDto request = PolicyPurchaseRequestDto.builder()
                .vehicleId(1L)
                .coverageType("COMPREHENSIVE")
                .build();

        DuplicatePolicyException exception = assertThrows(
                DuplicatePolicyException.class,
                () -> policyPurchaseService.purchasePolicy(request, 1L)
        );

        assertTrue(exception.getMessage().contains("already exists for vehicle ID 1"));

        // No new policy must be saved
        verify(policyRepository, never()).save(any(Policy.class));
        verify(coverageRepository, never()).save(any(Coverage.class));
    }

    @Test
    @DisplayName("Should reject purchase when customer does not own vehicle")
    void shouldRejectPurchaseForUnownedVehicle() {
        // Vehicle 1 belongs to customer 1. Customer 2 tries to purchase.
        PolicyPurchaseRequestDto request = PolicyPurchaseRequestDto.builder()
                .vehicleId(1L)
                .coverageType("COMPREHENSIVE")
                .build();

        assertThrows(
                AccessDeniedException.class,
                () -> policyPurchaseService.purchasePolicy(request, 2L)
        );

        verify(policyRepository, never()).save(any(Policy.class));
    }
}
