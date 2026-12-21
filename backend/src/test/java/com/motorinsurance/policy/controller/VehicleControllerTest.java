package com.motorinsurance.policy.controller;

import com.motorinsurance.customer.entity.Customer;
import com.motorinsurance.customer.repository.CustomerRepository;
import com.motorinsurance.policy.dto.CreateVehicleRequestDto;
import com.motorinsurance.policy.dto.VehicleResponseDto;
import com.motorinsurance.policy.exception.DuplicateVehicleException;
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
class VehicleControllerTest {

    @Mock
    private VehicleService vehicleService;

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private VehicleController vehicleController;

    private SecurityUser authenticatedCustomer;
    private Customer customerProfile;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        // User ID = 1L
        User user = User.builder()
                .id(1L)
                .email("customer1@test.com")
                .role(UserRole.POLICYHOLDER)
                .active(true)
                .build();
        authenticatedCustomer = new SecurityUser(user);

        // Customer ID = 10L (deliberately different from User ID = 1L)
        customerProfile = Customer.builder()
                .id(10L)
                .userId(1L)
                .fullName("Customer One")
                .build();
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    private void authenticate() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(
                        authenticatedCustomer, null, authenticatedCustomer.getAuthorities()
                )
        );
    }

    @Test
    @DisplayName("GET /api/vehicles/my returns customer's registered vehicles using resolved Customer.id")
    void shouldReturnCustomerVehicles() {
        authenticate();

        when(customerRepository.findByUserId(1L)).thenReturn(Optional.of(customerProfile));

        VehicleResponseDto vehicle1 = VehicleResponseDto.builder()
                .vehicleId(1L)
                .ownerCustomerId(10L)
                .registrationNumber("KA-01-AB-1234")
                .make("Honda")
                .model("City")
                .year(2022)
                .defaultInsuredDeclaredValue(BigDecimal.valueOf(850000.00))
                .fuelType("PETROL")
                .build();

        when(vehicleService.getCustomerVehicles(10L)).thenReturn(List.of(vehicle1));

        List<VehicleResponseDto> result = vehicleController.getMyVehicles();

        assertNotNull(result);
        assertEquals(1, result.size());
        assertEquals("KA-01-AB-1234", result.get(0).getRegistrationNumber());
        verify(vehicleService).getCustomerVehicles(10L);
    }

    @Test
    @DisplayName("GET /api/vehicles/{vehicleId} returns specific vehicle when owned by Customer.id")
    void shouldReturnSpecificVehicleWhenOwned() {
        authenticate();

        when(customerRepository.findByUserId(1L)).thenReturn(Optional.of(customerProfile));

        VehicleResponseDto vehicle = VehicleResponseDto.builder()
                .vehicleId(1L)
                .ownerCustomerId(10L)
                .registrationNumber("KA-01-AB-1234")
                .make("Honda")
                .model("City")
                .year(2022)
                .build();

        when(vehicleService.getVehicleForCustomer(1L, 10L)).thenReturn(vehicle);

        VehicleResponseDto result = vehicleController.getVehicleById(1L);

        assertNotNull(result);
        assertEquals(1L, result.getVehicleId());
        verify(vehicleService).getVehicleForCustomer(1L, 10L);
    }

    @Test
    @DisplayName("GET /api/vehicles/{vehicleId} throws AccessDeniedException when not owned by Customer.id")
    void shouldThrowAccessDeniedWhenNotOwned() {
        authenticate();

        when(customerRepository.findByUserId(1L)).thenReturn(Optional.of(customerProfile));

        when(vehicleService.getVehicleForCustomer(2L, 10L))
                .thenThrow(new AccessDeniedException("Access denied: You do not own vehicle ID 2"));

        assertThrows(AccessDeniedException.class, () -> vehicleController.getVehicleById(2L));
        verify(vehicleService).getVehicleForCustomer(2L, 10L);
    }

    @Test
    @DisplayName("POST /api/vehicles registers vehicle and returns 201 Created with customerId derived from auth context")
    void shouldRegisterVehicleForAuthenticatedPolicyholder() {
        authenticate();

        when(customerRepository.findByUserId(1L)).thenReturn(Optional.of(customerProfile));

        CreateVehicleRequestDto request = CreateVehicleRequestDto.builder()
                .registrationNumber("KA-05-MC-5678")
                .make("Hyundai")
                .model("i20")
                .manufactureYear(2023)
                .build();

        VehicleResponseDto responseDto = VehicleResponseDto.builder()
                .vehicleId(99L)
                .ownerCustomerId(10L)
                .registrationNumber("KA-05-MC-5678")
                .make("Hyundai")
                .model("i20")
                .year(2023)
                .defaultInsuredDeclaredValue(BigDecimal.valueOf(700000.00))
                .fuelType("PETROL")
                .build();

        when(vehicleService.registerVehicleForCustomer(request, 10L)).thenReturn(responseDto);

        ResponseEntity<VehicleResponseDto> response = vehicleController.registerVehicle(request);

        assertNotNull(response);
        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(99L, response.getBody().getVehicleId());
        assertEquals(10L, response.getBody().getOwnerCustomerId());
        assertEquals("KA-05-MC-5678", response.getBody().getRegistrationNumber());

        // Crucial security test: verify customerId is derived from Customer.id (10L), not request
        verify(vehicleService).registerVehicleForCustomer(request, 10L);
    }

    @Test
    @DisplayName("POST /api/vehicles propagates DuplicateVehicleException when registration number already exists")
    void shouldPropagateDuplicateVehicleException() {
        authenticate();

        when(customerRepository.findByUserId(1L)).thenReturn(Optional.of(customerProfile));

        CreateVehicleRequestDto request = CreateVehicleRequestDto.builder()
                .registrationNumber("KA-01-AB-1234")
                .make("Honda")
                .model("City")
                .manufactureYear(2022)
                .build();

        when(vehicleService.registerVehicleForCustomer(request, 10L))
                .thenThrow(new DuplicateVehicleException("A vehicle with registration number KA-01-AB-1234 is already registered"));

        assertThrows(DuplicateVehicleException.class, () -> vehicleController.registerVehicle(request));
        verify(vehicleService).registerVehicleForCustomer(request, 10L);
    }

    @Test
    @DisplayName("POST /api/vehicles throws AccessDeniedException when caller is unauthenticated")
    void shouldThrowAccessDeniedWhenUnauthenticated() {
        // No authentication set in SecurityContextHolder
        CreateVehicleRequestDto request = CreateVehicleRequestDto.builder()
                .registrationNumber("KA-05-MC-5678")
                .make("Hyundai")
                .model("i20")
                .manufactureYear(2023)
                .build();

        assertThrows(AccessDeniedException.class, () -> vehicleController.registerVehicle(request));
        verifyNoInteractions(vehicleService);
    }

    @Test
    @DisplayName("POST /api/vehicles throws AccessDeniedException when customer profile is not found")
    void shouldThrowAccessDeniedWhenNoCustomerProfileFound() {
        authenticate();

        when(customerRepository.findByUserId(1L)).thenReturn(Optional.empty());

        CreateVehicleRequestDto request = CreateVehicleRequestDto.builder()
                .registrationNumber("KA-05-MC-5678")
                .make("Hyundai")
                .model("i20")
                .manufactureYear(2023)
                .build();

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> vehicleController.registerVehicle(request)
        );

        assertTrue(exception.getMessage().contains("No customer profile found for user ID 1"));
        verifyNoInteractions(vehicleService);
    }
}
