package com.motorinsurance.security;

import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import com.motorinsurance.user.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for CustomUserDetailsService.
 *
 * Verifies:
 * 1. Valid user lookup by email.
 * 2. Invalid / unknown email handling.
 * 3. Inactive vs active user status mapping.
 * 4. Role-to-authority mapping (ROLE_ prefix and raw name).
 */
@ExtendWith(MockitoExtension.class)
class CustomUserDetailsServiceTest {

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CustomUserDetailsService userDetailsService;

    private User activePolicyholder;
    private User activeAdjuster;
    private User activeAdmin;
    private User inactiveUser;

    @BeforeEach
    void setUp() {
        activePolicyholder = User.builder()
                .id(1L)
                .email("policyholder@test.com")
                .passwordHash("$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy")
                .role(UserRole.POLICYHOLDER)
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();

        activeAdjuster = User.builder()
                .id(2L)
                .email("adjuster@test.com")
                .passwordHash("$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy")
                .role(UserRole.ADJUSTER)
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();

        activeAdmin = User.builder()
                .id(3L)
                .email("admin@test.com")
                .passwordHash("$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy")
                .role(UserRole.ADMIN)
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();

        inactiveUser = User.builder()
                .id(4L)
                .email("inactive@test.com")
                .passwordHash("$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy")
                .role(UserRole.ADJUSTER)
                .active(false)
                .createdAt(LocalDateTime.now())
                .build();
    }

    @Test
    void shouldLoadUserByUsernameSuccessfully() {
        when(userRepository.findByEmail("policyholder@test.com"))
                .thenReturn(Optional.of(activePolicyholder));

        UserDetails userDetails = userDetailsService.loadUserByUsername("policyholder@test.com");

        assertNotNull(userDetails);
        assertEquals("policyholder@test.com", userDetails.getUsername());
        assertEquals("$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy", userDetails.getPassword());
        assertTrue(userDetails.isEnabled());
        assertTrue(userDetails.isAccountNonExpired());
        assertTrue(userDetails.isAccountNonLocked());
        assertTrue(userDetails.isCredentialsNonExpired());
        verify(userRepository).findByEmail("policyholder@test.com");
    }

    @Test
    void shouldThrowUsernameNotFoundExceptionWhenEmailDoesNotExist() {
        when(userRepository.findByEmail("unknown@test.com"))
                .thenReturn(Optional.empty());

        UsernameNotFoundException ex = assertThrows(
                UsernameNotFoundException.class,
                () -> userDetailsService.loadUserByUsername("unknown@test.com")
        );

        assertTrue(ex.getMessage().contains("User not found with email: unknown@test.com"));
    }

    @Test
    void shouldThrowUsernameNotFoundExceptionWhenEmailIsNullOrEmpty() {
        assertThrows(
                UsernameNotFoundException.class,
                () -> userDetailsService.loadUserByUsername(null)
        );

        assertThrows(
                UsernameNotFoundException.class,
                () -> userDetailsService.loadUserByUsername("   ")
        );
    }

    @Test
    void shouldCorrectlyReflectActiveUserStatusAsEnabled() {
        when(userRepository.findByEmail("adjuster@test.com"))
                .thenReturn(Optional.of(activeAdjuster));

        UserDetails userDetails = userDetailsService.loadUserByUsername("adjuster@test.com");

        assertTrue(userDetails.isEnabled());
    }

    @Test
    void shouldCorrectlyReflectInactiveUserStatusAsDisabled() {
        when(userRepository.findByEmail("inactive@test.com"))
                .thenReturn(Optional.of(inactiveUser));

        UserDetails userDetails = userDetailsService.loadUserByUsername("inactive@test.com");

        assertFalse(userDetails.isEnabled(), "Inactive user must have isEnabled() == false");
    }

    @Test
    void shouldMapPolicyholderRoleToAuthorities() {
        when(userRepository.findByEmail("policyholder@test.com"))
                .thenReturn(Optional.of(activePolicyholder));

        UserDetails userDetails = userDetailsService.loadUserByUsername("policyholder@test.com");

        List<String> authorities = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        assertTrue(authorities.contains("ROLE_POLICYHOLDER"), "Must contain ROLE_POLICYHOLDER");
        assertTrue(authorities.contains("POLICYHOLDER"), "Must contain POLICYHOLDER authority");
    }

    @Test
    void shouldMapAdjusterRoleToAuthorities() {
        when(userRepository.findByEmail("adjuster@test.com"))
                .thenReturn(Optional.of(activeAdjuster));

        UserDetails userDetails = userDetailsService.loadUserByUsername("adjuster@test.com");

        List<String> authorities = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        assertTrue(authorities.contains("ROLE_ADJUSTER"), "Must contain ROLE_ADJUSTER");
        assertTrue(authorities.contains("ADJUSTER"), "Must contain ADJUSTER authority");
    }

    @Test
    void shouldMapAdminRoleToAuthorities() {
        when(userRepository.findByEmail("admin@test.com"))
                .thenReturn(Optional.of(activeAdmin));

        UserDetails userDetails = userDetailsService.loadUserByUsername("admin@test.com");

        List<String> authorities = userDetails.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();

        assertTrue(authorities.contains("ROLE_ADMIN"), "Must contain ROLE_ADMIN");
        assertTrue(authorities.contains("ADMIN"), "Must contain ADMIN authority");
    }

    @Test
    void shouldHandleCaseInsensitiveEmailLookup() {
        when(userRepository.findByEmail("adjuster@test.com"))
                .thenReturn(Optional.of(activeAdjuster));

        UserDetails userDetails = userDetailsService.loadUserByUsername("  ADJUSTER@TEST.COM  ");

        assertNotNull(userDetails);
        assertEquals("adjuster@test.com", userDetails.getUsername());
    }
}
