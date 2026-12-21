package com.motorinsurance.policy.service;

import com.motorinsurance.policy.dto.CreateVehicleRequestDto;
import com.motorinsurance.policy.dto.VehicleResponseDto;
import com.motorinsurance.policy.entity.Vehicle;
import com.motorinsurance.policy.exception.DuplicateVehicleException;
import com.motorinsurance.policy.exception.VehicleNotFoundException;
import com.motorinsurance.policy.repository.VehicleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.access.AccessDeniedException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {

    @Mock
    private VehicleRepository vehicleRepository;

    private VehicleService vehicleService;

    private Vehicle hyundaiI20;
    private Vehicle hondaCity;
    private Vehicle customer2Swift;

    @BeforeEach
    void setUp() {
        vehicleService = new VehicleService(vehicleRepository);

        hyundaiI20 = Vehicle.builder()
                .id(1L)
                .customerId(1L)
                .registrationNumber("KA-01-AB-1234")
                .make("Hyundai")
                .model("i20")
                .manufactureYear((short) 2024)
                .createdAt(LocalDateTime.now())
                .build();

        hondaCity = Vehicle.builder()
                .id(2L)
                .customerId(1L)
                .registrationNumber("KA-05-CD-5678")
                .make("Honda")
                .model("City")
                .manufactureYear((short) 2022)
                .createdAt(LocalDateTime.now())
                .build();

        customer2Swift = Vehicle.builder()
                .id(3L)
                .customerId(2L)
                .registrationNumber("DL-01-EF-9012")
                .make("Maruti Suzuki")
                .model("Swift")
                .manufactureYear((short) 2023)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    @DisplayName("Should retrieve only vehicles belonging to the specified customer from repository")
    void shouldRetrieveCustomerVehicles() {
        when(vehicleRepository.findByCustomerId(1L)).thenReturn(List.of(hyundaiI20, hondaCity));
        when(vehicleRepository.findByCustomerId(2L)).thenReturn(List.of(customer2Swift));
        when(vehicleRepository.findByCustomerId(999L)).thenReturn(List.of());

        List<VehicleResponseDto> customer1Vehicles = vehicleService.getCustomerVehicles(1L);
        assertNotNull(customer1Vehicles);
        assertEquals(2, customer1Vehicles.size());
        assertTrue(customer1Vehicles.stream().allMatch(v -> v.getOwnerCustomerId().equals(1L)));
        assertEquals("KA-01-AB-1234", customer1Vehicles.get(0).getRegistrationNumber());
        assertEquals("Hyundai", customer1Vehicles.get(0).getMake());
        assertEquals("i20", customer1Vehicles.get(0).getModel());
        assertEquals(2024, customer1Vehicles.get(0).getYear());

        List<VehicleResponseDto> customer2Vehicles = vehicleService.getCustomerVehicles(2L);
        assertNotNull(customer2Vehicles);
        assertEquals(1, customer2Vehicles.size());
        assertEquals("DL-01-EF-9012", customer2Vehicles.get(0).getRegistrationNumber());

        List<VehicleResponseDto> unknownCustomerVehicles = vehicleService.getCustomerVehicles(999L);
        assertTrue(unknownCustomerVehicles.isEmpty());
    }

    @Test
    @DisplayName("Should retrieve vehicle by ID and customer when owned")
    void shouldRetrieveVehicleByIdAndCustomerWhenOwned() {
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(hyundaiI20));

        VehicleResponseDto vehicle = vehicleService.getVehicleForCustomer(1L, 1L);
        assertNotNull(vehicle);
        assertEquals(1L, vehicle.getVehicleId());
        assertEquals(1L, vehicle.getOwnerCustomerId());
        assertEquals("Hyundai", vehicle.getMake());
        assertEquals("i20", vehicle.getModel());
        assertEquals("KA-01-AB-1234", vehicle.getRegistrationNumber());
        assertEquals(2024, vehicle.getYear());
        assertNotNull(vehicle.getDefaultInsuredDeclaredValue());
    }

    @Test
    @DisplayName("Should throw AccessDeniedException when customer does not own the vehicle")
    void shouldRejectRetrievalWhenVehicleNotOwnedByCustomer() {
        when(vehicleRepository.findById(1L)).thenReturn(Optional.of(hyundaiI20));

        AccessDeniedException exception = assertThrows(
                AccessDeniedException.class,
                () -> vehicleService.getVehicleForCustomer(1L, 2L)
        );
        assertTrue(exception.getMessage().contains("You do not own vehicle ID 1"));
    }

    @Test
    @DisplayName("Should throw VehicleNotFoundException when vehicle ID is invalid or not found")
    void shouldThrowVehicleNotFoundException() {
        when(vehicleRepository.findById(9999L)).thenReturn(Optional.empty());

        assertThrows(VehicleNotFoundException.class, () -> vehicleService.getVehicle(null));
        assertThrows(VehicleNotFoundException.class, () -> vehicleService.getVehicle(0L));
        assertThrows(VehicleNotFoundException.class, () -> vehicleService.getVehicle(-5L));
        assertThrows(VehicleNotFoundException.class, () -> vehicleService.getVehicle(9999L));
    }

    @Test
    @DisplayName("Should register new vehicle and persist it to repository")
    void shouldRegisterNewVehicle() {
        Vehicle newVehicle = Vehicle.builder()
                .customerId(55L)
                .registrationNumber("KA-04-MM-7777")
                .make("Volkswagen")
                .model("Taigun")
                .manufactureYear((short) 2023)
                .build();

        Vehicle savedVehicle = Vehicle.builder()
                .id(777L)
                .customerId(55L)
                .registrationNumber("KA-04-MM-7777")
                .make("Volkswagen")
                .model("Taigun")
                .manufactureYear((short) 2023)
                .build();

        when(vehicleRepository.save(any(Vehicle.class))).thenReturn(savedVehicle);

        VehicleResponseDto result = vehicleService.registerVehicle(newVehicle);
        assertNotNull(result);
        assertEquals(777L, result.getVehicleId());
        assertEquals("Volkswagen", result.getMake());
        assertEquals(55L, result.getOwnerCustomerId());
        verify(vehicleRepository).save(any(Vehicle.class));
    }

    @Test
    @DisplayName("Should register vehicle for customer successfully with normalized registration number")
    void shouldRegisterVehicleForCustomerSuccessfully() {
        CreateVehicleRequestDto request = CreateVehicleRequestDto.builder()
                .registrationNumber("ka-05-mc-1234")
                .make("Hyundai")
                .model("Verna")
                .manufactureYear(2023)
                .build();

        when(vehicleRepository.findByRegistrationNumber("KA-05-MC-1234")).thenReturn(Optional.empty());

        Vehicle saved = Vehicle.builder()
                .id(101L)
                .customerId(42L)
                .registrationNumber("KA-05-MC-1234")
                .make("Hyundai")
                .model("Verna")
                .manufactureYear((short) 2023)
                .createdAt(LocalDateTime.now())
                .build();

        when(vehicleRepository.save(any(Vehicle.class))).thenReturn(saved);

        VehicleResponseDto response = vehicleService.registerVehicleForCustomer(request, 42L);

        assertNotNull(response);
        assertEquals(101L, response.getVehicleId());
        assertEquals(42L, response.getOwnerCustomerId());
        assertEquals("KA-05-MC-1234", response.getRegistrationNumber());
        assertEquals("Hyundai", response.getMake());
        assertEquals("Verna", response.getModel());
        assertEquals(2023, response.getYear());
        assertNotNull(response.getDefaultInsuredDeclaredValue());
        assertEquals("PETROL", response.getFuelType());
    }

    @Test
    @DisplayName("Should trim and uppercase registration number when saving for customer")
    void shouldNormalizeRegistrationNumberWhenRegisteringForCustomer() {
        CreateVehicleRequestDto request = CreateVehicleRequestDto.builder()
                .registrationNumber("   dl-01-xy-9999   ")
                .make("Tata")
                .model("Nexon")
                .manufactureYear(2022)
                .build();

        when(vehicleRepository.findByRegistrationNumber("DL-01-XY-9999")).thenReturn(Optional.empty());

        Vehicle saved = Vehicle.builder()
                .id(102L)
                .customerId(15L)
                .registrationNumber("DL-01-XY-9999")
                .make("Tata")
                .model("Nexon")
                .manufactureYear((short) 2022)
                .createdAt(LocalDateTime.now())
                .build();

        when(vehicleRepository.save(any(Vehicle.class))).thenReturn(saved);

        VehicleResponseDto response = vehicleService.registerVehicleForCustomer(request, 15L);

        assertNotNull(response);
        assertEquals("DL-01-XY-9999", response.getRegistrationNumber());
    }

    @Test
    @DisplayName("Should throw DuplicateVehicleException when registration number already exists")
    void shouldThrowDuplicateVehicleExceptionWhenRegistrationNumberExists() {
        CreateVehicleRequestDto request = CreateVehicleRequestDto.builder()
                .registrationNumber("KA-01-AB-1234")
                .make("Honda")
                .model("City")
                .manufactureYear(2023)
                .build();

        when(vehicleRepository.findByRegistrationNumber("KA-01-AB-1234"))
                .thenReturn(Optional.of(hyundaiI20));

        DuplicateVehicleException exception = assertThrows(
                DuplicateVehicleException.class,
                () -> vehicleService.registerVehicleForCustomer(request, 1L)
        );

        assertTrue(exception.getMessage().contains("KA-01-AB-1234 is already registered"));
    }

    @Test
    @DisplayName("Should throw IllegalArgumentException when request or customerId is null")
    void shouldThrowIllegalArgumentExceptionWhenRequestOrCustomerIdIsNull() {
        CreateVehicleRequestDto request = CreateVehicleRequestDto.builder()
                .registrationNumber("KA-01-AB-1234")
                .make("Honda")
                .model("City")
                .manufactureYear(2023)
                .build();

        assertThrows(IllegalArgumentException.class, () -> vehicleService.registerVehicleForCustomer(null, 1L));
        assertThrows(IllegalArgumentException.class, () -> vehicleService.registerVehicleForCustomer(request, null));
    }
}
