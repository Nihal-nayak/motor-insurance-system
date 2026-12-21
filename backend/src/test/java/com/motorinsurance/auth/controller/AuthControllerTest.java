package com.motorinsurance.auth.controller;

import com.motorinsurance.auth.dto.LoginRequestDto;
import com.motorinsurance.auth.dto.LoginResponseDto;
import com.motorinsurance.auth.service.AuthenticationService;
import com.motorinsurance.user.enums.UserRole;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for AuthController.
 */
@ExtendWith(MockitoExtension.class)
class AuthControllerTest {

    @Mock
    private AuthenticationService authenticationService;

    @InjectMocks
    private AuthController authController;

    private LoginRequestDto requestDto;
    private LoginResponseDto responseDto;

    @BeforeEach
    void setUp() {
        requestDto = LoginRequestDto.builder()
                .email("adjuster@insurance.com")
                .password("Password123!")
                .build();

        responseDto = LoginResponseDto.builder()
                .userId(10L)
                .email("adjuster@insurance.com")
                .role(UserRole.ADJUSTER)
                .message("Authentication successful")
                .build();
    }

    @Test
    void shouldReturnOkWithLoginResponseOnValidCredentials() {
        when(authenticationService.login(requestDto)).thenReturn(responseDto);

        ResponseEntity<LoginResponseDto> response = authController.login(requestDto);

        assertEquals(HttpStatus.OK, response.getStatusCode());
        assertNotNull(response.getBody());
        assertEquals(10L, response.getBody().getUserId());
        assertEquals("adjuster@insurance.com", response.getBody().getEmail());
        assertEquals(UserRole.ADJUSTER, response.getBody().getRole());
        assertEquals("Authentication successful", response.getBody().getMessage());
        verify(authenticationService).login(requestDto);
    }
}
