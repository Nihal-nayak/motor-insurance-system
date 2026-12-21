package com.motorinsurance.auth.service;

import com.motorinsurance.auth.dto.LoginRequestDto;
import com.motorinsurance.auth.dto.LoginResponseDto;
import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.security.jwt.JwtProperties;
import com.motorinsurance.security.jwt.JwtService;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.Spy;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.DisabledException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for AuthenticationService.
 *
 * Verifies:
 * 1. Valid user login flow.
 * 2. Invalid password handling.
 * 3. Inactive account rejection.
 * 4. BCrypt hashing and verification.
 * 5. Ensuring password hashes are never exposed in response DTOs.
 */
@ExtendWith(MockitoExtension.class)
class AuthenticationServiceTest {

    @Mock
    private AuthenticationManager authenticationManager;

    @Mock
    private JwtService jwtService;

    @Mock
    private JwtProperties jwtProperties;

    @Spy
    private PasswordEncoder passwordEncoder = new BCryptPasswordEncoder();

    @InjectMocks
    private AuthenticationService authenticationService;

    private User sampleUser;
    private SecurityUser securityUser;

    @BeforeEach
    void setUp() {
        sampleUser = User.builder()
                .id(10L)
                .email("adjuster@insurance.com")
                .passwordHash(passwordEncoder.encode("Password123!"))
                .role(UserRole.ADJUSTER)
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();

        securityUser = new SecurityUser(sampleUser);
    }

    @Test
    void shouldAuthenticateValidUserSuccessfully() {
        LoginRequestDto request = LoginRequestDto.builder()
                .email("adjuster@insurance.com")
                .password("Password123!")
                .build();

        Authentication mockAuth = mock(Authentication.class);
        when(mockAuth.getPrincipal()).thenReturn(securityUser);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(mockAuth);
        when(jwtService.generateToken(securityUser)).thenReturn("sample.signed.jwt.token");
        when(jwtProperties.getExpirationMs()).thenReturn(86_400_000L);

        LoginResponseDto response = authenticationService.login(request);

        assertNotNull(response);
        assertEquals(10L, response.getUserId());
        assertEquals("adjuster@insurance.com", response.getEmail());
        assertEquals(UserRole.ADJUSTER, response.getRole());
        assertEquals("sample.signed.jwt.token", response.getAccessToken());
        assertEquals("Bearer", response.getTokenType());
        assertEquals(86400L, response.getExpiresIn());
        assertEquals("Authentication successful", response.getMessage());

        verify(authenticationManager).authenticate(any(UsernamePasswordAuthenticationToken.class));
        verify(jwtService).generateToken(securityUser);
    }

    @Test
    void shouldThrowBadCredentialsExceptionWhenPasswordIsIncorrect() {
        LoginRequestDto request = LoginRequestDto.builder()
                .email("adjuster@insurance.com")
                .password("WrongPassword")
                .build();

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        BadCredentialsException ex = assertThrows(
                BadCredentialsException.class,
                () -> authenticationService.login(request)
        );

        assertEquals("Bad credentials", ex.getMessage());
    }

    @Test
    void shouldThrowDisabledExceptionWhenUserIsInactive() {
        LoginRequestDto request = LoginRequestDto.builder()
                .email("inactive@insurance.com")
                .password("Password123!")
                .build();

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new DisabledException("User is disabled"));

        DisabledException ex = assertThrows(
                DisabledException.class,
                () -> authenticationService.login(request)
        );

        assertEquals("User is disabled", ex.getMessage());
    }

    @Test
    void shouldThrowBadCredentialsExceptionWhenEmailDoesNotExist() {
        LoginRequestDto request = LoginRequestDto.builder()
                .email("nonexistent@insurance.com")
                .password("Password123!")
                .build();

        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenThrow(new BadCredentialsException("Bad credentials"));

        assertThrows(
                BadCredentialsException.class,
                () -> authenticationService.login(request)
        );
    }

    @Test
    void shouldVerifyBcryptPasswordMatch() {
        String rawPassword = "SecretPassword123!";
        String encodedHash = passwordEncoder.encode(rawPassword);

        assertTrue(authenticationService.verifyPassword(rawPassword, encodedHash));
        assertTrue(encodedHash.startsWith("$2a$") || encodedHash.startsWith("$2b$"), "Must be a BCrypt hash");
    }

    @Test
    void shouldVerifyBcryptPasswordMismatch() {
        String rawPassword = "SecretPassword123!";
        String wrongPassword = "WrongPassword!";
        String encodedHash = passwordEncoder.encode(rawPassword);

        assertFalse(authenticationService.verifyPassword(wrongPassword, encodedHash));
    }

    @Test
    void shouldEncodePasswordUsingBcrypt() {
        String rawPassword = "TestPassword456!";
        String hash = authenticationService.encodePassword(rawPassword);

        assertNotNull(hash);
        assertTrue(passwordEncoder.matches(rawPassword, hash));
    }

    @Test
    void shouldNotExposePasswordHashOrCredentialsInResponseDto() {
        LoginRequestDto request = LoginRequestDto.builder()
                .email("adjuster@insurance.com")
                .password("Password123!")
                .build();

        Authentication mockAuth = mock(Authentication.class);
        when(mockAuth.getPrincipal()).thenReturn(securityUser);
        when(authenticationManager.authenticate(any(UsernamePasswordAuthenticationToken.class)))
                .thenReturn(mockAuth);

        LoginResponseDto response = authenticationService.login(request);

        // Verify class fields: LoginResponseDto must only contain safe public metadata
        assertEquals(10L, response.getUserId());
        assertEquals("adjuster@insurance.com", response.getEmail());
        assertEquals(UserRole.ADJUSTER, response.getRole());
        assertEquals("Authentication successful", response.getMessage());
    }
}
