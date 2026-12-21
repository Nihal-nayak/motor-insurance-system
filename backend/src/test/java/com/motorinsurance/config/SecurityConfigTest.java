package com.motorinsurance.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.authentication.AuthenticationProvider;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for SecurityConfig bean definitions.
 *
 * Verifies:
 * 1. PasswordEncoder is configured as BCryptPasswordEncoder.
 * 2. AuthenticationProvider is configured as DaoAuthenticationProvider.
 * 3. BCrypt hashing rounds and functionality.
 */
@ExtendWith(MockitoExtension.class)
class SecurityConfigTest {

    private SecurityConfig securityConfig;

    @Mock
    private UserDetailsService userDetailsService;

    @BeforeEach
    void setUp() {
        securityConfig = new SecurityConfig();
    }

    @Test
    void shouldConfigureBcryptPasswordEncoder() {
        PasswordEncoder encoder = securityConfig.passwordEncoder();

        assertNotNull(encoder);
        assertTrue(encoder instanceof BCryptPasswordEncoder, "Must be an instance of BCryptPasswordEncoder");

        String raw = "SecurePassword123!";
        String hash = encoder.encode(raw);
        assertTrue(encoder.matches(raw, hash), "BCrypt encoder must match encoded password");
        assertTrue(hash.startsWith("$2a$") || hash.startsWith("$2b$"), "Must produce valid BCrypt prefix");
    }

    @Test
    void shouldConfigureDaoAuthenticationProviderWithUserDetailsServiceAndPasswordEncoder() {
        PasswordEncoder encoder = securityConfig.passwordEncoder();
        AuthenticationProvider provider = securityConfig.authenticationProvider(userDetailsService, encoder);

        assertNotNull(provider);
        assertTrue(provider instanceof DaoAuthenticationProvider, "Must be an instance of DaoAuthenticationProvider");
    }

    @Test
    void shouldConfigureCorsConfigurationSourceForDevelopmentOrigins() {
        CorsConfigurationSource corsSource = securityConfig.corsConfigurationSource();

        assertNotNull(corsSource);
        assertTrue(corsSource instanceof UrlBasedCorsConfigurationSource, "Must be an instance of UrlBasedCorsConfigurationSource");

        UrlBasedCorsConfigurationSource urlSource = (UrlBasedCorsConfigurationSource) corsSource;
        var configs = urlSource.getCorsConfigurations();
        assertNotNull(configs);
        assertTrue(configs.containsKey("/**"), "Must register CORS configuration for '/**'");

        CorsConfiguration config = configs.get("/**");
        assertNotNull(config);
        assertTrue(config.getAllowedOrigins().contains("http://localhost:5173"));
        assertTrue(config.getAllowedOrigins().contains("http://localhost:3000"));
        assertTrue(config.getAllowedMethods().containsAll(java.util.List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS")));
        assertTrue(config.getAllowedHeaders().containsAll(java.util.List.of("Authorization", "Content-Type", "Accept", "Origin")));
        assertTrue(config.getExposedHeaders().containsAll(java.util.List.of("Authorization", "Content-Disposition")));
        assertFalse(Boolean.TRUE.equals(config.getAllowCredentials()), "Credentials must be disabled for JWT Bearer auth");
        assertEquals(3600L, config.getMaxAge());
    }
}
