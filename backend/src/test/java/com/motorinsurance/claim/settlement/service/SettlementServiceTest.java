package com.motorinsurance.claim.settlement.service;

import com.motorinsurance.audit.service.AuditLogService;
import com.motorinsurance.claim.entity.Claim;
import com.motorinsurance.claim.enums.ClaimStatus;
import com.motorinsurance.claim.repository.ClaimRepository;
import com.motorinsurance.claim.security.ClaimAuthorizationService;
import com.motorinsurance.claim.service.ClaimWorkflowService;
import com.motorinsurance.claim.settlement.dto.SettlementResponseDto;
import com.motorinsurance.claim.settlement.dto.SimulatePayoutRequestDto;
import com.motorinsurance.claim.settlement.entity.Settlement;
import com.motorinsurance.claim.settlement.enums.PaymentStatus;
import com.motorinsurance.claim.settlement.mapper.SettlementMapper;
import com.motorinsurance.claim.settlement.repository.SettlementRepository;
import com.motorinsurance.policy.entity.Coverage;
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.repository.CoverageRepository;
import com.motorinsurance.policy.repository.PolicyRepository;
import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Tests settlement calculation, coverage limits, and simulated payout.
 */
@ExtendWith(MockitoExtension.class)
class SettlementServiceTest {

    @Mock
    private ClaimRepository claimRepository;

    @Mock
    private ClaimWorkflowService claimWorkflowService;

    @Mock
    private ClaimAuthorizationService claimAuthorizationService;

    @Mock
    private PolicyRepository policyRepository;

    @Mock
    private CoverageRepository coverageRepository;

    @Mock
    private SettlementRepository settlementRepository;

    @Mock
    private SettlementMapper settlementMapper;

    @Mock
    private AuditLogService auditLogService;

    @InjectMocks
    private SettlementService settlementService;

    private Claim claim;
    private Policy policy;
    private Coverage coverage;

    @BeforeEach
    void setUp() {
        authenticate(101L, UserRole.ADJUSTER);

        claim = Claim.builder()
                .id(1L)
                .claimNumber("CLM-1001")
                .policyId(8L)
                .status(ClaimStatus.APPROVED)
                .reportedLoss(new BigDecimal("25000.00"))
                .build();

        policy = Policy.builder()
                .id(8L)
                .currencyCode("INR")
                .build();

        coverage = Coverage.builder()
                .policyId(8L)
                .coverageType("OWN_DAMAGE")
                .limitAmount(new BigDecimal("100000.00"))
                .deductibleAmount(new BigDecimal("2000.00"))
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void calculatesPayableAmountAfterDeductible() {
        stubApprovedClaim();
        when(settlementRepository.save(any(Settlement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(settlementMapper.toResponseDto(any(Settlement.class)))
                .thenAnswer(invocation -> {
                    Settlement saved = invocation.getArgument(0);
                    return SettlementResponseDto.builder()
                            .approvedAmount(saved.getApprovedAmount())
                            .paymentStatus(saved.getPaymentStatus())
                            .build();
                });

        SettlementResponseDto response = settlementService.createSettlement("CLM-1001");

        assertEquals(new BigDecimal("23000.00"), response.getApprovedAmount());
        assertEquals(PaymentStatus.PENDING, response.getPaymentStatus());
        verify(claimWorkflowService).updateClaimStatus("CLM-1001", ClaimStatus.SETTLEMENT_PENDING);
        verify(auditLogService).record(eq(101L), eq(1L), eq("SETTLEMENT_CREATED"), any());
    }

    @Test
    void capsSettlementAtRemainingCoverageLimit() {
        coverage.setLimitAmount(new BigDecimal("10000.00"));
        coverage.setDeductibleAmount(new BigDecimal("500.00"));
        claim.setReportedLoss(new BigDecimal("50000.00"));

        Claim earlierClaim = Claim.builder().id(2L).policyId(8L).build();
        Settlement earlier = Settlement.builder()
                .claimId(2L)
                .approvedAmount(new BigDecimal("8000.00"))
                .paymentStatus(PaymentStatus.PAID)
                .build();

        stubApprovedClaim();
        when(claimRepository.findByPolicyId(8L)).thenReturn(List.of(claim, earlierClaim));
        when(settlementRepository.findByClaimIdIn(List.of(1L, 2L))).thenReturn(List.of(earlier));
        when(settlementRepository.save(any(Settlement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(settlementMapper.toResponseDto(any(Settlement.class)))
                .thenAnswer(invocation -> SettlementResponseDto.builder()
                        .approvedAmount(((Settlement) invocation.getArgument(0)).getApprovedAmount())
                        .build());

        SettlementResponseDto response = settlementService.createSettlement("CLM-1001");

        assertEquals(new BigDecimal("1500.00"), response.getApprovedAmount());
    }

    @Test
    void rejectsAmountThatDoesNotExceedZeroAfterDeductible() {
        claim.setReportedLoss(new BigDecimal("1000.00"));
        stubApprovedClaim();

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> settlementService.createSettlement("CLM-1001")
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        verify(settlementRepository, never()).save(any());
    }

    @Test
    void rejectsDuplicateSettlement() {
        when(claimAuthorizationService.verifyCanManageClaim("CLM-1001")).thenReturn(claim);
        when(settlementRepository.existsByClaimId(1L)).thenReturn(true);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> settlementService.createSettlement("CLM-1001")
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(claimWorkflowService, never()).updateClaimStatus(any(), any());
    }

    @Test
    void successfulPayoutMarksSettlementPaidAndClaimSettled() {
        claim.setStatus(ClaimStatus.SETTLEMENT_PENDING);
        Settlement settlement = Settlement.builder()
                .id(9L)
                .claimId(1L)
                .approvedAmount(new BigDecimal("23000.00"))
                .paymentStatus(PaymentStatus.PENDING)
                .build();

        when(claimAuthorizationService.verifyCanManageClaim("CLM-1001")).thenReturn(claim);
        when(settlementRepository.findByClaimId(1L)).thenReturn(Optional.of(settlement));
        when(settlementRepository.save(any(Settlement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(settlementMapper.toResponseDto(any(Settlement.class)))
                .thenAnswer(invocation -> {
                    Settlement saved = invocation.getArgument(0);
                    return SettlementResponseDto.builder()
                            .paymentStatus(saved.getPaymentStatus())
                            .paymentReference(saved.getPaymentReference())
                            .build();
                });

        SettlementResponseDto response = settlementService.simulatePayout(
                "CLM-1001",
                SimulatePayoutRequestDto.builder().simulateFailure(false).build()
        );

        assertEquals(PaymentStatus.PAID, response.getPaymentStatus());
        assertTrue(response.getPaymentReference().startsWith("PAY-SIM-"));
        verify(claimWorkflowService).updateClaimStatus("CLM-1001", ClaimStatus.SETTLED);
        verify(auditLogService).record(eq(101L), eq(1L), eq("PAYOUT_SUCCEEDED"), any());
    }

    @Test
    void failedPayoutDoesNotSettleTheClaim() {
        claim.setStatus(ClaimStatus.SETTLEMENT_PENDING);
        Settlement settlement = Settlement.builder()
                .id(9L)
                .claimId(1L)
                .approvedAmount(new BigDecimal("23000.00"))
                .paymentStatus(PaymentStatus.PENDING)
                .build();

        when(claimAuthorizationService.verifyCanManageClaim("CLM-1001")).thenReturn(claim);
        when(settlementRepository.findByClaimId(1L)).thenReturn(Optional.of(settlement));
        when(settlementRepository.save(any(Settlement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));
        when(settlementMapper.toResponseDto(any(Settlement.class)))
                .thenAnswer(invocation -> {
                    Settlement saved = invocation.getArgument(0);
                    return SettlementResponseDto.builder()
                            .paymentStatus(saved.getPaymentStatus())
                            .paidAt(saved.getPaidAt())
                            .build();
                });

        SettlementResponseDto response = settlementService.simulatePayout(
                "CLM-1001",
                SimulatePayoutRequestDto.builder().simulateFailure(true).build()
        );

        assertEquals(PaymentStatus.FAILED, response.getPaymentStatus());
        assertNull(response.getPaidAt());
        verify(claimWorkflowService, never()).updateClaimStatus(any(), any());
        verify(auditLogService).record(eq(101L), eq(1L), eq("PAYOUT_FAILED"), any());
    }

    @Test
    void alreadyPaidSettlementCannotBePaidAgain() {
        claim.setStatus(ClaimStatus.SETTLEMENT_PENDING);
        Settlement settlement = Settlement.builder()
                .claimId(1L)
                .paymentStatus(PaymentStatus.PAID)
                .build();

        when(claimAuthorizationService.verifyCanManageClaim("CLM-1001")).thenReturn(claim);
        when(settlementRepository.findByClaimId(1L)).thenReturn(Optional.of(settlement));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> settlementService.simulatePayout(
                        "CLM-1001",
                        SimulatePayoutRequestDto.builder().simulateFailure(false).build()
                )
        );

        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        verify(settlementRepository, never()).save(any());
    }

    @Test
    void enforcesCoverageLimitWhenReportedLossIsHigher() {
        claim.setReportedLoss(new BigDecimal("50000.00"));
        coverage.setLimitAmount(new BigDecimal("10000.00"));
        coverage.setDeductibleAmount(new BigDecimal("1000.00"));
        stubApprovedClaim();
        when(settlementRepository.save(any(Settlement.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        ArgumentCaptor<Settlement> captor = ArgumentCaptor.forClass(Settlement.class);
        when(settlementMapper.toResponseDto(captor.capture()))
                .thenReturn(SettlementResponseDto.builder().build());

        settlementService.createSettlement("CLM-1001");

        verify(settlementRepository).save(captor.capture());
        assertEquals(new BigDecimal("9000.00"), captor.getValue().getApprovedAmount());
    }

    @Test
    void rejectsSettlementWhenClaimIsNotApproved() {
        claim.setStatus(ClaimStatus.UNDER_REVIEW);
        when(claimAuthorizationService.verifyCanManageClaim("CLM-1001")).thenReturn(claim);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> settlementService.createSettlement("CLM-1001")
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertTrue(exception.getReason().contains("APPROVED"));
        verify(settlementRepository, never()).save(any());
    }

    @Test
    void rejectsPayoutWhenClaimIsNotSettlementPending() {
        claim.setStatus(ClaimStatus.APPROVED);
        Settlement settlement = Settlement.builder()
                .claimId(1L)
                .paymentStatus(PaymentStatus.PENDING)
                .build();

        when(claimAuthorizationService.verifyCanManageClaim("CLM-1001")).thenReturn(claim);
        when(settlementRepository.findByClaimId(1L)).thenReturn(Optional.of(settlement));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> settlementService.simulatePayout(
                        "CLM-1001",
                        SimulatePayoutRequestDto.builder().simulateFailure(false).build()
                )
        );

        assertEquals(HttpStatus.BAD_REQUEST, exception.getStatusCode());
        assertTrue(exception.getReason().contains("SETTLEMENT_PENDING"));
    }

    @Test
    void getSettlementReturnsDtoWhenFound() {
        Settlement settlement = Settlement.builder()
                .id(1L)
                .claimId(1L)
                .approvedAmount(new BigDecimal("23000.00"))
                .currencyCode("INR")
                .paymentStatus(PaymentStatus.PENDING)
                .build();

        SettlementResponseDto expectedDto = SettlementResponseDto.builder()
                .id(1L)
                .claimId(1L)
                .approvedAmount(new BigDecimal("23000.00"))
                .currencyCode("INR")
                .paymentStatus(PaymentStatus.PENDING)
                .build();

        when(claimAuthorizationService.verifyCanAccessClaim("CLM-1001")).thenReturn(claim);
        when(settlementRepository.findByClaimId(1L)).thenReturn(Optional.of(settlement));
        when(settlementMapper.toResponseDto(settlement)).thenReturn(expectedDto);

        SettlementResponseDto result = settlementService.getSettlement("CLM-1001");

        assertEquals(new BigDecimal("23000.00"), result.getApprovedAmount());
        assertEquals("INR", result.getCurrencyCode());
        assertEquals(PaymentStatus.PENDING, result.getPaymentStatus());
    }

    @Test
    void getSettlementThrowsNotFoundWhenNoSettlementExists() {
        when(claimAuthorizationService.verifyCanAccessClaim("CLM-1001")).thenReturn(claim);
        when(settlementRepository.findByClaimId(1L)).thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> settlementService.getSettlement("CLM-1001")
        );

        assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    }

    private void stubApprovedClaim() {
        when(claimAuthorizationService.verifyCanManageClaim("CLM-1001")).thenReturn(claim);
        when(settlementRepository.existsByClaimId(1L)).thenReturn(false);
        when(policyRepository.findById(8L)).thenReturn(Optional.of(policy));
        when(coverageRepository.findByPolicyId(8L)).thenReturn(List.of(coverage));
        lenient().when(claimRepository.findByPolicyId(8L)).thenReturn(List.of(claim));
        lenient().when(settlementRepository.findByClaimIdIn(List.of(1L))).thenReturn(List.of());
    }

    private void authenticate(Long userId, UserRole role) {
        SecurityUser principal = new SecurityUser(User.builder()
                .id(userId)
                .email("adjuster@test.com")
                .role(role)
                .active(true)
                .passwordHash("hash")
                .build());
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        principal, null, principal.getAuthorities()
                )
        );
    }
}
