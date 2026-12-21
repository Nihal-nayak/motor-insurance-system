package com.motorinsurance.auth.controller;

import com.motorinsurance.auth.dto.LoginRequestDto;
import com.motorinsurance.auth.dto.LoginResponseDto;
import com.motorinsurance.auth.dto.RegistrationRequestDto;
import com.motorinsurance.auth.dto.RegistrationResponseDto;
import com.motorinsurance.auth.service.AuthenticationService;

import jakarta.validation.Valid;

import lombok.RequiredArgsConstructor;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * REST controller responsible for user authentication and registration endpoints.
 *
 * All endpoints mapped under /api/auth/** are configured as public in SecurityConfig.
 */
@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthenticationService authenticationService;

    /**
     * Authenticates a user by email and password.
     *
     * @param request credentials payload
     * @return 200 OK with safe user details on success
     */
    @PostMapping("/login")
    public ResponseEntity<LoginResponseDto> login(@Valid @RequestBody LoginRequestDto request) {
        LoginResponseDto response = authenticationService.login(request);
        return ResponseEntity.ok(response);
    }

    /**
     * Registers a new policyholder user and creates the corresponding customer profile.
     *
     * @param request registration payload with email, password, fullName, and phone
     * @return 201 Created with safe user details on success
     */
    @PostMapping("/register")
    public ResponseEntity<RegistrationResponseDto> register(@Valid @RequestBody RegistrationRequestDto request) {
        RegistrationResponseDto response = authenticationService.register(request);
        return ResponseEntity.status(HttpStatus.CREATED).body(response);
    }
}
