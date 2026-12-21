package com.motorinsurance.policy.service;

import com.motorinsurance.claim.security.ClaimAuthorizationService;
import com.motorinsurance.customer.entity.Customer;
import com.motorinsurance.customer.repository.CustomerRepository;
import com.motorinsurance.policy.controller.PolicyController;
import com.motorinsurance.policy.dto.CoverageResponseDto;
import com.motorinsurance.policy.dto.PolicyResponseDto;
import com.motorinsurance.policy.entity.Coverage;
import com.motorinsurance.policy.entity.Policy;
import com.motorinsurance.policy.mapper.CoverageMapper;
import com.motorinsurance.policy.mapper.PolicyMapper;
import com.motorinsurance.policy.repository.CoverageRepository;
import com.motorinsurance.policy.repository.PolicyRepository;
import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PolicyRetrievalTest {

    @Mock
    private PolicyRepository policyRepository;

    @Mock
    private CoverageRepository coverageRepository;

    @Mock
    private CustomerRepository customerRepository;

    @Mock
    private PolicyMapper policyMapper;

    @Mock
    private CoverageMapper coverageMapper;

    @Mock
    private ClaimAuthorizationService claimAuthorizationService;

    private PolicyService policyService;
    private PolicyController policyController;

    private SecurityUser customerUser1;
    private SecurityUser customerUser2;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        customerUser1 = new SecurityUser(User.builder()
                .id(1L)
                .email("customer1@test.com")
                .role(UserRole.POLICYHOLDER)
                .active(true)
                .build());

        customerUser2 = new SecurityUser(User.builder()
                .id(2L)
                .email("customer2@test.com")
                .role(UserRole.POLICYHOLDER)
                .active(true)
                .build());

        policyService = new PolicyService(
                policyRepository,
                coverageRepository,
                customerRepository,
                policyMapper,
                coverageMapper
        );

        policyController = new PolicyController(policyService, claimAuthorizationService);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate(SecurityUser user) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(user, null, user.getAuthorities())
        );
    }

    @Test
    @DisplayName("Scenario 10: Customer retrieves own policy enriched with coverages")
    void shouldRetrieveCustomerOwnPolicies() {
        authenticate(customerUser1);

        Customer customer = Customer.builder()
                .id(10L)
                .userId(1L)
                .fullName("Test Customer 1")
                .build();
        when(customerRepository.findByUserId(1L)).thenReturn(Optional.of(customer));

        Policy policy1 = Policy.builder()
                .id(101L)
                .policyNumber("POL-1001")
                .customerId(10L)
                .vehicleId(1L)
                .status("ACTIVE")
                .startDate(LocalDate.now())
                .endDate(LocalDate.now().plusYears(1))
                .build();

        Coverage coverage1 = Coverage.builder()
                .id(201L)
                .policyId(101L)
                .coverageType("COMPREHENSIVE")
                .limitAmount(BigDecimal.valueOf(850000.00))
                .deductibleAmount(BigDecimal.valueOf(2000.00))
                .build();

        when(policyRepository.findByCustomerId(10L)).thenReturn(List.of(policy1));
        when(coverageRepository.findByPolicyId(101L)).thenReturn(List.of(coverage1));

        when(policyMapper.toResponseDto(policy1)).thenReturn(
                PolicyResponseDto.builder()
                        .id(101L)
                        .policyNumber("POL-1001")
                        .customerId(10L)
                        .vehicleId(1L)
                        .status("ACTIVE")
                        .build()
        );

        when(coverageMapper.toResponseDto(coverage1)).thenReturn(
                CoverageResponseDto.builder()
                        .id(201L)
                        .policyId(101L)
                        .coverageType("COMPREHENSIVE")
                        .build()
        );

        List<PolicyResponseDto> result = policyController.getMyPolicies();

        assertNotNull(result);
        assertEquals(1, result.size());
        PolicyResponseDto returnedPolicy = result.get(0);
        assertEquals("POL-1001", returnedPolicy.getPolicyNumber());
        assertEquals(10L, returnedPolicy.getCustomerId());
        assertNotNull(returnedPolicy.getCoverages());
        assertEquals(1, returnedPolicy.getCoverages().size());
        assertEquals("COMPREHENSIVE", returnedPolicy.getCoverages().get(0).getCoverageType());
    }

    @Test
    @DisplayName("Scenario 11: Customer cannot retrieve another customer's policy")
    void shouldBlockCustomerFromRetrievingAnotherCustomersPolicy() {
        authenticate(customerUser1);

        // Customer 1 tries to access POL-2002 which belongs to customer 2.
        doThrow(new AccessDeniedException("Access denied: You do not own policy POL-2002"))
                .when(claimAuthorizationService).verifyCanAccessPolicy("POL-2002");

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> policyController.getPolicyByNumber("POL-2002")
        );

        assertTrue(exception.getMessage().contains("You do not own policy POL-2002"));
        verify(policyRepository, never()).findByPolicyNumber("POL-2002");
    }
}
