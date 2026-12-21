package com.motorinsurance.auth.service;

import com.motorinsurance.auth.dto.LoginRequestDto;
import com.motorinsurance.auth.dto.LoginResponseDto;
import com.motorinsurance.auth.dto.RegistrationRequestDto;
import com.motorinsurance.auth.dto.RegistrationResponseDto;
import com.motorinsurance.auth.exception.DuplicateEmailException;
import com.motorinsurance.customer.entity.Customer;
import com.motorinsurance.customer.repository.CustomerRepository;
import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.security.jwt.JwtProperties;
import com.motorinsurance.security.jwt.JwtService;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import com.motorinsurance.user.repository.UserRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Service responsible for user authentication and password verification operations.
 *
 * Coordinates between Spring Security's AuthenticationManager and application DTOs.
 */
@Service
@RequiredArgsConstructor
@Slf4j
public class AuthenticationService {

    private final AuthenticationManager authenticationManager;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final JwtProperties jwtProperties;
    private final UserRepository userRepository;
    private final CustomerRepository customerRepository;

    /**
     * Authenticates user credentials using Spring Security.
     *
     * Validates:
     * 1. User existence (email)
     * 2. BCrypt password verification
     * 3. Account active/enabled status
     *
     * Upon successful authentication, generates and returns a signed JWT access token.
     *
     * @param request login payload containing email and raw password
     * @return safe LoginResponseDto containing accessToken without credentials or hashes
     */
    public LoginResponseDto login(LoginRequestDto request) {
        String email = request.getEmail() != null ? request.getEmail().trim() : "";

        log.info("Attempting authentication for email: {}", email);

        // Delegate credential verification to Spring Security's AuthenticationManager
        Authentication authentication = authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(email, request.getPassword())
        );

        SecurityUser securityUser = (SecurityUser) authentication.getPrincipal();
        log.info("Authentication successful for userId: {}, role: {}", securityUser.getId(), securityUser.getRole());

        String accessToken = jwtService.generateToken(securityUser);
        long expiresInSeconds = jwtProperties.getExpirationMs() / 1000L;

        return LoginResponseDto.builder()
                .userId(securityUser.getId())
                .email(securityUser.getEmail())
                .role(securityUser.getRole())
                .accessToken(accessToken)
                .tokenType("Bearer")
                .expiresIn(expiresInSeconds)
                .message("Authentication successful")
                .build();
    }

    /**
     * Registers a new policyholder user and creates the corresponding customer profile.
     *
     * Both the User and Customer records are saved within a single transaction.
     * Role is always set to POLICYHOLDER; active is always true.
     * The client cannot override role or active status.
     *
     * @param request registration payload with email, password, fullName, and phone
     * @return safe RegistrationResponseDto without credentials or hashes
     * @throws DuplicateEmailException if the email is already registered
     */
    @Transactional
    public RegistrationResponseDto register(RegistrationRequestDto request) {
        String email = request.getEmail().trim().toLowerCase();

        // Check for duplicate email
        if (userRepository.existsByEmail(email)) {
            throw new DuplicateEmailException("Email is already registered: " + email);
        }

        // Create user with encoded password, hardcoded POLICYHOLDER role, and active = true
        User user = User.builder()
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(UserRole.POLICYHOLDER)
                .active(true)
                .build();

        User savedUser = userRepository.save(user);
        log.info("User registered: userId={}, email={}, role={}", savedUser.getId(), email, savedUser.getRole());

        // Create corresponding customer profile linked to the new user
        Customer customer = Customer.builder()
                .userId(savedUser.getId())
                .fullName(request.getFullName().trim())
                .phone(request.getPhone().trim())
                .build();

        customerRepository.save(customer);
        log.info("Customer profile created: userId={}, customerId={}", savedUser.getId(), customer.getId());

        return RegistrationResponseDto.builder()
                .userId(savedUser.getId())
                .email(savedUser.getEmail())
                .role(savedUser.getRole())
                .message("Registration successful")
                .build();
    }

    /**
     * Verifies whether a raw password matches a stored BCrypt password hash.
     *
     * @param rawPassword plain text password
     * @param encodedPassword stored BCrypt hash
     * @return true if matches, false otherwise
     */
    public boolean verifyPassword(String rawPassword, String encodedPassword) {
        return passwordEncoder.matches(rawPassword, encodedPassword);
    }

    /**
     * Hashes a raw password using the configured BCrypt password encoder.
     *
     * @param rawPassword plain text password
     * @return BCrypt hash string
     */
    public String encodePassword(String rawPassword) {
        return passwordEncoder.encode(rawPassword);
    }
}
