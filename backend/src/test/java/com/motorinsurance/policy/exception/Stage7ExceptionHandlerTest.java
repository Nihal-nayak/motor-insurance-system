package com.motorinsurance.policy.exception;

import com.motorinsurance.claim.exception.GlobalExceptionHandler;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;

import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class Stage7ExceptionHandlerTest {

    private GlobalExceptionHandler exceptionHandler;

    @BeforeEach
    void setUp() {
        exceptionHandler = new GlobalExceptionHandler();
    }

    @Test
    @DisplayName("VehicleNotFoundException maps to HTTP 404 NOT_FOUND")
    void shouldHandleVehicleNotFoundException() {
        VehicleNotFoundException ex = new VehicleNotFoundException("Vehicle not found with ID: 999");
        ResponseEntity<Map<String, String>> response = exceptionHandler.handleVehicleNotFound(ex);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Vehicle Not Found", response.getBody().get("error"));
        assertEquals("Vehicle not found with ID: 999", response.getBody().get("message"));
    }

    @Test
    @DisplayName("InvalidCoverageException maps to HTTP 400 BAD_REQUEST")
    void shouldHandleInvalidCoverageException() {
        InvalidCoverageException ex = new InvalidCoverageException("Unsupported coverage type: UNKNOWN");
        ResponseEntity<Map<String, String>> response = exceptionHandler.handleInvalidCoverage(ex);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Invalid Coverage Selection", response.getBody().get("error"));
        assertEquals("Unsupported coverage type: UNKNOWN", response.getBody().get("message"));
    }

    @Test
    @DisplayName("PaymentFailedException maps to HTTP 400 BAD_REQUEST")
    void shouldHandlePaymentFailedException() {
        PaymentFailedException ex = new PaymentFailedException("Simulated payment failed: Card declined");
        ResponseEntity<Map<String, String>> response = exceptionHandler.handlePaymentFailed(ex);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Simulated Payment Failed", response.getBody().get("error"));
        assertEquals("Simulated payment failed: Card declined", response.getBody().get("message"));
    }

    @Test
    @DisplayName("DuplicatePolicyException maps to HTTP 409 CONFLICT")
    void shouldHandleDuplicatePolicyException() {
        DuplicatePolicyException ex = new DuplicatePolicyException("An active policy (POL-1001) already exists for vehicle ID 1");
        ResponseEntity<Map<String, String>> response = exceptionHandler.handleDuplicatePolicy(ex);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Duplicate Policy", response.getBody().get("error"));
        assertEquals("An active policy (POL-1001) already exists for vehicle ID 1", response.getBody().get("message"));
    }

    @Test
    @DisplayName("DuplicateVehicleException maps to HTTP 409 CONFLICT")
    void shouldHandleDuplicateVehicleException() {
        DuplicateVehicleException ex = new DuplicateVehicleException("A vehicle with registration number KA-01-AB-1234 is already registered");
        ResponseEntity<Map<String, String>> response = exceptionHandler.handleDuplicateVehicle(ex);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Duplicate Vehicle", response.getBody().get("error"));
        assertEquals("A vehicle with registration number KA-01-AB-1234 is already registered", response.getBody().get("message"));
    }

    @Test
    @DisplayName("AccessDeniedException maps to HTTP 403 FORBIDDEN")
    void shouldHandleAccessDeniedException() {
        AccessDeniedException ex = new AccessDeniedException("Access denied: You do not own vehicle ID 1");
        ResponseEntity<Map<String, String>> response = exceptionHandler.handleAccessDenied(ex);

        assertEquals(HttpStatus.FORBIDDEN, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals("Forbidden", response.getBody().get("error"));
    }
}
