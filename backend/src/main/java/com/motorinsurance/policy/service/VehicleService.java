package com.motorinsurance.policy.service;

import com.motorinsurance.policy.dto.CreateVehicleRequestDto;
import com.motorinsurance.policy.dto.VehicleResponseDto;
import com.motorinsurance.policy.entity.Vehicle;
import com.motorinsurance.policy.exception.DuplicateVehicleException;
import com.motorinsurance.policy.exception.VehicleNotFoundException;
import com.motorinsurance.policy.repository.VehicleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

/**
 * Service managing registered vehicles associated with insurance customers.
 * Backed by MySQL vehicles table via VehicleRepository.
 *
 * Provides database vehicle lookup, customer vehicle inventory, and
 * ownership verification for quote generation and policy purchase.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class VehicleService {

    private final VehicleRepository vehicleRepository;

    /**
     * Retrieves all vehicles registered to a specific customer ID from the database.
     *
     * @param customerId ID of the customer (references customers.id)
     * @return list of vehicles owned by the customer
     */
    @Transactional(readOnly = true)
    public List<VehicleResponseDto> getCustomerVehicles(Long customerId) {
        if (customerId == null) {
            return List.of();
        }
        return vehicleRepository.findByCustomerId(customerId).stream()
                .map(this::toResponseDto)
                .toList();
    }

    /**
     * Retrieves a vehicle by ID from MySQL.
     *
     * @param vehicleId ID of the vehicle
     * @return VehicleResponseDto
     * @throws VehicleNotFoundException if vehicle is not found or ID is invalid
     */
    @Transactional(readOnly = true)
    public VehicleResponseDto getVehicle(Long vehicleId) {
        if (vehicleId == null || vehicleId <= 0) {
            throw new VehicleNotFoundException("Invalid vehicle ID: " + vehicleId);
        }
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new VehicleNotFoundException("Vehicle not found with ID: " + vehicleId));
        return toResponseDto(vehicle);
    }

    /**
     * Retrieves a vehicle by ID and validates customer ownership against MySQL records.
     *
     * @param vehicleId ID of the vehicle
     * @param customerId ID of the authenticated customer (references customers.id)
     * @return VehicleResponseDto
     * @throws VehicleNotFoundException if vehicle does not exist
     * @throws AccessDeniedException if vehicle belongs to another customer
     */
    @Transactional(readOnly = true)
    public VehicleResponseDto getVehicleForCustomer(Long vehicleId, Long customerId) {
        if (vehicleId == null || vehicleId <= 0) {
            throw new VehicleNotFoundException("Invalid vehicle ID: " + vehicleId);
        }
        Vehicle vehicle = vehicleRepository.findById(vehicleId)
                .orElseThrow(() -> new VehicleNotFoundException("Vehicle not found with ID: " + vehicleId));

        if (customerId == null || !customerId.equals(vehicle.getCustomerId())) {
            log.warn("Access violation: Customer {} attempted to access vehicle {} owned by customer {}",
                    customerId, vehicleId, vehicle.getCustomerId());
            throw new AccessDeniedException("Access denied: You do not own vehicle ID " + vehicleId);
        }
        return toResponseDto(vehicle);
    }

    /**
     * Registers a new vehicle for the authenticated customer.
     * Enforces registration number normalization and checks for duplicates.
     * The customerId is derived strictly on the server to prevent IDOR attacks.
     *
     * @param request validated vehicle creation payload
     * @param customerId ID of the authenticated customer (references customers.id)
     * @return persisted VehicleResponseDto
     * @throws DuplicateVehicleException if a vehicle with the normalized registration number already exists
     */
    @Transactional
    public VehicleResponseDto registerVehicleForCustomer(CreateVehicleRequestDto request, Long customerId) {
        if (request == null) {
            throw new IllegalArgumentException("Vehicle request cannot be null");
        }
        if (customerId == null) {
            throw new IllegalArgumentException("Customer ID cannot be null");
        }

        String normalizedRegNumber = request.getRegistrationNumber().trim().toUpperCase();

        // Check if registration number already exists in MySQL
        if (vehicleRepository.findByRegistrationNumber(normalizedRegNumber).isPresent()) {
            log.warn("Vehicle registration rejected: duplicate registration number {}", normalizedRegNumber);
            throw new DuplicateVehicleException(
                    "A vehicle with registration number " + normalizedRegNumber + " is already registered"
            );
        }

        // Build entity strictly matching existing MySQL vehicles schema
        Vehicle vehicle = Vehicle.builder()
                .customerId(customerId)
                .registrationNumber(normalizedRegNumber)
                .make(request.getMake().trim())
                .model(request.getModel().trim())
                .manufactureYear(request.getManufactureYear())
                .build();

        Vehicle saved = vehicleRepository.save(vehicle);
        log.info("Vehicle registered successfully: vehicleId={}, registrationNumber={}, customerId={}",
                saved.getId(), saved.getRegistrationNumber(), customerId);

        return toResponseDto(saved);
    }

    /**
     * Registers a new vehicle in the MySQL database.
     *
     * @param vehicle vehicle entity to persist
     * @return persisted VehicleResponseDto
     */
    @Transactional
    public VehicleResponseDto registerVehicle(Vehicle vehicle) {
        if (vehicle == null) {
            throw new IllegalArgumentException("Vehicle cannot be null");
        }
        Vehicle saved = vehicleRepository.save(vehicle);
        return toResponseDto(saved);
    }

    /**
     * Maps a persistent Vehicle entity to a VehicleResponseDto.
     *
     * @param vehicle entity from MySQL
     * @return populated DTO
     */
    public VehicleResponseDto toResponseDto(Vehicle vehicle) {
        if (vehicle == null) {
            return null;
        }
        return VehicleResponseDto.builder()
                .vehicleId(vehicle.getId())
                .ownerCustomerId(vehicle.getCustomerId())
                .registrationNumber(vehicle.getRegistrationNumber())
                .make(vehicle.getMake())
                .model(vehicle.getModel())
                .year(vehicle.getManufactureYear() != null ? vehicle.getManufactureYear().intValue() : null)
                .defaultInsuredDeclaredValue(calculateDefaultIdv(vehicle))
                .fuelType("PETROL")
                .build();
    }

    /**
     * Estimates default Insured Declared Value (IDV) based on manufacture year and depreciation.
     */
    private BigDecimal calculateDefaultIdv(Vehicle vehicle) {
        int currentYear = LocalDate.now().getYear();
        int year = vehicle.getManufactureYear() != null ? vehicle.getManufactureYear().intValue() : currentYear;
        int age = Math.max(0, currentYear - year);

        // Baseline 850,000 for standard passenger car, depreciated 10% per year of age (minimum 50%)
        BigDecimal baseline = BigDecimal.valueOf(850000.00);
        BigDecimal factor = BigDecimal.valueOf(Math.max(0.50, 1.0 - (age * 0.10)));
        return baseline.multiply(factor).setScale(2, RoundingMode.HALF_UP);
    }
}
