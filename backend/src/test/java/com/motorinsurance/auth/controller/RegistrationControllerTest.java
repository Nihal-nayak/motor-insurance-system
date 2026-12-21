package com.motorinsurance.auth.controller;

import com.motorinsurance.auth.dto.RegistrationRequestDto;
import com.motorinsurance.auth.dto.RegistrationResponseDto;
import com.motorinsurance.auth.exception.DuplicateEmailException;
import com.motorinsurance.auth.service.AuthenticationService;
import com.motorinsurance.user.enums.UserRole;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for the registration endpoint in AuthController.
 */
@ExtendWith(MockitoExtension.class)
class RegistrationControllerTest {

    @Mock
    private AuthenticationService authenticationService;

    @InjectMocks
    private AuthController authController;

    @Test
    void shouldReturnCreatedOnSuccessfulRegistration() {
        RegistrationRequestDto request = RegistrationRequestDto.builder()
                .email("demo@motorinsurance.com")
                .password("Demo@12345")
                .fullName("Demo Customer")
                .phone("9876543210")
                .build();

        RegistrationResponseDto responseDto = RegistrationResponseDto.builder()
                .userId(100L)
                .email("demo@motorinsurance.com")
                .role(UserRole.POLICYHOLDER)
                .message("Registration successful")
                .build();

        when(authenticationService.register(request)).thenReturn(responseDto);

        ResponseEntity<RegistrationResponseDto> response = authController.register(request);

        assertEquals(HttpStatus.CREATED, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(100L, response.getBody().getUserId());
        assertEquals("demo@motorinsurance.com", response.getBody().getEmail());
        assertEquals(UserRole.POLICYHOLDER, response.getBody().getRole());
        assertEquals("Registration successful", response.getBody().getMessage());
        verify(authenticationService).register(request);
    }

    @Test
    void shouldPropagateExceptionOnDuplicateEmail() {
        RegistrationRequestDto request = RegistrationRequestDto.builder()
                .email("existing@motorinsurance.com")
                .password("Demo@12345")
                .fullName("Existing User")
                .phone("9876543210")
                .build();

        when(authenticationService.register(request))
                .thenThrow(new DuplicateEmailException("Email is already registered: existing@motorinsurance.com"));

        assertThrows(DuplicateEmailException.class, () -> authController.register(request));
    }
}
