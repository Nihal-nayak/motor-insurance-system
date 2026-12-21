package com.motorinsurance.policy.controller;

import com.motorinsurance.customer.entity.Customer;
import com.motorinsurance.customer.repository.CustomerRepository;
import com.motorinsurance.policy.dto.CreateVehicleRequestDto;
import com.motorinsurance.policy.dto.VehicleResponseDto;
import com.motorinsurance.policy.service.VehicleService;
import com.motorinsurance.security.SecurityUtils;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Controller exposing endpoints for customer vehicles.
 */
@RestController
@RequestMapping("/api/vehicles")
@RequiredArgsConstructor
public class VehicleController {

    private final VehicleService vehicleService;
    private final CustomerRepository customerRepository;

    /**
     * Retrieves all registered vehicles belonging to the currently authenticated policyholder.
     * Follows the ownership chain: User ID -> Customer.user_id -> Customer.id -> Vehicle.customer_id.
     *
     * Example: GET /api/vehicles/my
     *
     * @return list of vehicles owned by the authenticated customer
     */
    @GetMapping("/my")
    @PreAuthorize("hasRole('POLICYHOLDER')")
    public List<VehicleResponseDto> getMyVehicles() {
        Long userId = SecurityUtils.getCurrentUserId();
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("Access denied: No customer profile found for user ID " + userId));
        return vehicleService.getCustomerVehicles(customer.getId());
    }

    /**
     * Retrieves a specific vehicle by ID, ensuring the authenticated policyholder owns it.
     *
     * Example: GET /api/vehicles/1
     *
     * @param vehicleId ID of the vehicle
     * @return vehicle details
     */
    @GetMapping("/{vehicleId}")
    @PreAuthorize("hasRole('POLICYHOLDER')")
    public VehicleResponseDto getVehicleById(@PathVariable Long vehicleId) {
        Long userId = SecurityUtils.getCurrentUserId();
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("Access denied: No customer profile found for user ID " + userId));
        return vehicleService.getVehicleForCustomer(vehicleId, customer.getId());
    }

    /**
     * Registers a new vehicle for the currently authenticated policyholder.
     * Follows the ownership chain: User ID -> Customer.user_id -> Customer.id -> Vehicle.customer_id.
     * The customerId is derived securely on the server and cannot be spoofed by the client.
     *
     * Example: POST /api/vehicles
     *
     * @param request vehicle registration payload
     * @return 201 Created with persisted VehicleResponseDto
     */
    @PostMapping
    @PreAuthorize("hasRole('POLICYHOLDER')")
    public ResponseEntity<VehicleResponseDto> registerVehicle(
            @Valid @RequestBody CreateVehicleRequestDto request) {

        Long userId = SecurityUtils.getCurrentUserId();
        Customer customer = customerRepository.findByUserId(userId)
                .orElseThrow(() -> new AccessDeniedException("Access denied: No customer profile found for user ID " + userId));

        VehicleResponseDto response = vehicleService.registerVehicleForCustomer(request, customer.getId());
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
