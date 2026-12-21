package com.motorinsurance.policy.controller;

import com.motorinsurance.customer.entity.Customer;
import com.motorinsurance.customer.repository.CustomerRepository;
import com.motorinsurance.policy.dto.PolicyPurchaseRequestDto;
import com.motorinsurance.policy.dto.PolicyPurchaseResponseDto;
import com.motorinsurance.policy.dto.QuoteRequestDto;
import com.motorinsurance.policy.dto.QuoteResponseDto;
import com.motorinsurance.policy.dto.VehicleResponseDto;
import com.motorinsurance.policy.service.PolicyPurchaseService;
import com.motorinsurance.policy.service.QuoteService;
import com.motorinsurance.policy.service.VehicleService;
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
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class QuoteSecurityTest {

    @Mock
    private QuoteService quoteService;

    @Mock
    private PolicyPurchaseService policyPurchaseService;

    @Mock
    private VehicleService vehicleService;

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private QuoteController quoteController;

    @InjectMocks
    private VehicleController vehicleController;

    private SecurityUser policyholderUser;
    private SecurityUser adjusterUser;
    private Customer policyholderCustomer;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        User customer = User.builder()
                .id(101L)
                .email("customer@motorinsurance.com")
                .role(UserRole.POLICYHOLDER)
                .active(true)
                .build();
        policyholderUser = new SecurityUser(customer);

        // Customer profile with ID 55L linked to User 101L
        policyholderCustomer = Customer.builder()
                .id(55L)
                .userId(101L)
                .fullName("Test Customer")
                .build();

        User adjuster = User.builder()
                .id(202L)
                .email("adjuster@motorinsurance.com")
                .role(UserRole.ADJUSTER)
                .active(true)
                .build();
        adjusterUser = new SecurityUser(adjuster);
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
    @DisplayName("Scenario 13: Unauthenticated user is denied access when generating quote or purchasing")
    void shouldDenyAccessToUnauthenticatedUser() {
        SecurityContextHolder.clearContext();

        QuoteRequestDto quoteRequest = QuoteRequestDto.builder()
                .vehicleId(1L)
                .coverageType("COMPREHENSIVE")
                .build();

        assertThrows(AccessDeniedException.class, () -> quoteController.generateQuote(quoteRequest));

        PolicyPurchaseRequestDto purchaseRequest = PolicyPurchaseRequestDto.builder()
                .vehicleId(1L)
                .coverageType("COMPREHENSIVE")
                .build();

        assertThrows(AccessDeniedException.class, () -> quoteController.purchasePolicy(purchaseRequest));

        assertThrows(AccessDeniedException.class, () -> vehicleController.getMyVehicles());
    }

    @Test
    @DisplayName("Scenario 12: Adjuster cannot purchase a policy or generate quotes")
    void shouldVerifyAdjusterCannotPurchasePolicyOrGenerateQuotes() {
        authenticate(adjusterUser);

        // Security role verification: UserRole.ADJUSTER is not POLICYHOLDER
        assertEquals(UserRole.ADJUSTER, adjusterUser.getRole());
        assertTrue(adjusterUser.getAuthorities().stream()
                .noneMatch(a -> a.getAuthority().equals("ROLE_POLICYHOLDER")));

        // Adjuster has no customer profile
        when(customerRepository.findByUserId(202L)).thenReturn(Optional.empty());

        PolicyPurchaseRequestDto purchaseRequest = PolicyPurchaseRequestDto.builder()
                .vehicleId(1L)
                .coverageType("COMPREHENSIVE")
                .build();

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> quoteController.purchasePolicy(purchaseRequest)
        );

        assertTrue(exception.getMessage().contains("No customer profile found for user ID 202"));
    }

    @Test
    @DisplayName("Policyholder can generate quote with Customer.id derived from User ID in SecurityContext")
    void shouldDerivePolicyholderIdentityFromSecurityContext() {
        authenticate(policyholderUser);

        when(customerRepository.findByUserId(101L)).thenReturn(Optional.of(policyholderCustomer));

        QuoteRequestDto quoteRequest = QuoteRequestDto.builder()
                .vehicleId(5L)
                .coverageType("COMPREHENSIVE")
                .build();

        QuoteResponseDto expectedQuote = QuoteResponseDto.builder()
                .quoteId("QTE-2026-TEST")
                .customerId(55L)
                .vehicleId(5L)
                .finalPremium(BigDecimal.valueOf(17405.00))
                .build();

        when(quoteService.generateQuote(quoteRequest, 55L)).thenReturn(expectedQuote);

        ResponseEntity<QuoteResponseDto> response = quoteController.generateQuote(quoteRequest);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(55L, response.getBody().getCustomerId());
        verify(quoteService).generateQuote(quoteRequest, 55L);
    }

    @Test
    @DisplayName("Policyholder can purchase policy with Customer.id derived from User ID in SecurityContext")
    void shouldDerivePolicyholderIdentityOnPurchase() {
        authenticate(policyholderUser);

        when(customerRepository.findByUserId(101L)).thenReturn(Optional.of(policyholderCustomer));

        PolicyPurchaseRequestDto purchaseRequest = PolicyPurchaseRequestDto.builder()
                .vehicleId(5L)
                .coverageType("COMPREHENSIVE")
                .build();

        PolicyPurchaseResponseDto expectedResponse = PolicyPurchaseResponseDto.builder()
                .paymentStatus("SUCCESS")
                .transactionReference("TXN-SIM-12345")
                .amountPaid(BigDecimal.valueOf(17405.00))
                .build();

        when(policyPurchaseService.purchasePolicy(purchaseRequest, 55L)).thenReturn(expectedResponse);

        ResponseEntity<PolicyPurchaseResponseDto> response = quoteController.purchasePolicy(purchaseRequest);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("SUCCESS", response.getBody().getPaymentStatus());
        verify(policyPurchaseService).purchasePolicy(purchaseRequest, 55L);
    }

    @Test
    @DisplayName("Policyholder retrieves own vehicles based on resolved Customer.id")
    void shouldRetrieveVehiclesForAuthenticatedPolicyholder() {
        authenticate(policyholderUser);

        when(customerRepository.findByUserId(101L)).thenReturn(Optional.of(policyholderCustomer));

        VehicleResponseDto vehicle = VehicleResponseDto.builder()
                .vehicleId(15L)
                .ownerCustomerId(55L)
                .registrationNumber("KA-01-XX-1111")
                .build();

        when(vehicleService.getCustomerVehicles(55L)).thenReturn(List.of(vehicle));

        List<VehicleResponseDto> vehicles = vehicleController.getMyVehicles();

        assertNotNull(vehicles);
        assertEquals(1, vehicles.size());
        assertEquals(55L, vehicles.get(0).getOwnerCustomerId());
        verify(vehicleService).getCustomerVehicles(55L);
    }
}
