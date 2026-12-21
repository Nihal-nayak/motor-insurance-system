package com.motorinsurance.security.jwt;

import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.util.Date;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Comprehensive unit tests for JwtService and Jackson 3 token handling.
 *
 * Verifies:
 * 1. Token generation with required claims (sub, userId, role, iss, iat, exp).
 * 2. Token signature validation.
 * 3. Valid token verification against active UserDetails.
 * 4. Expired token rejection.
 * 5. Malformed token rejection.
 * 6. Tampered token rejection.
 * 7. Missing/null token rejection.
 * 8. Invalid signing key rejection.
 */
class JwtServiceTest {

    private static final String VALID_SECRET = "secure-random-jwt-signing-secret-key-32-bytes-min!!";
    private static final String OTHER_SECRET = "different-secret-key-for-testing-invalid-signature!!";

    private JwtProperties jwtProperties;
    private JwtService jwtService;
    private ObjectMapper objectMapper;
    private SecurityUser activeUser;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();

        jwtProperties = new JwtProperties();
        jwtProperties.setSecret(VALID_SECRET);
        jwtProperties.setExpirationMs(3600000L); // 1 hour
        jwtProperties.setIssuer("motor-insurance-test");
        jwtProperties.validate();

        jwtService = new JwtService(jwtProperties, objectMapper);

        User domainUser = User.builder()
                .id(42L)
                .email("adjuster@motorinsurance.com")
                .passwordHash("bcrypt_encoded_password")
                .role(UserRole.ADJUSTER)
                .active(true)
                .createdAt(LocalDateTime.now())
                .build();
        activeUser = new SecurityUser(domainUser);
    }

    @Nested
    @DisplayName("JWT Generation & Claim Extraction")
    class GenerationAndExtractionTests {

        @Test
        @DisplayName("1. Generates valid token containing subject, userId, role, and issuer")
        void shouldGenerateValidTokenWithRequiredClaims() {
            String token = jwtService.generateToken(activeUser);

            assertNotNull(token);
            assertTrue(token.split("\\.").length == 3, "JWT must contain header, payload, and signature parts");

            Claims claims = jwtService.extractAllClaims(token);
            assertEquals("adjuster@motorinsurance.com", claims.getSubject());
            assertEquals("motor-insurance-test", claims.getIssuer());
            assertEquals(42L, jwtService.extractUserId(token));
            assertEquals("ADJUSTER", jwtService.extractRole(token));
            assertEquals("adjuster@motorinsurance.com", jwtService.extractEmail(token));
            assertNotNull(claims.getIssuedAt());
            assertNotNull(claims.getExpiration());
            assertTrue(claims.getExpiration().after(claims.getIssuedAt()));
        }

        @Test
        @DisplayName("Generates token with custom claims overload")
        void shouldGenerateTokenWithCustomClaims() {
            String token = jwtService.generateToken(99L, "admin@motorinsurance.com", "ADMIN");

            assertEquals(99L, jwtService.extractUserId(token));
            assertEquals("admin@motorinsurance.com", jwtService.extractEmail(token));
            assertEquals("ADMIN", jwtService.extractRole(token));
        }
    }

    @Nested
    @DisplayName("JWT Validation Scenarios")
    class ValidationTests {

        @Test
        @DisplayName("2 & 3. Valid token validates successfully against active user details")
        void shouldValidateValidTokenSuccessfully() {
            String token = jwtService.generateToken(activeUser);

            assertTrue(jwtService.validateToken(token));
            assertTrue(jwtService.isTokenValid(token, activeUser));
            assertFalse(jwtService.isTokenExpired(token));
        }

        @Test
        @DisplayName("Valid token rejected when user details email does not match")
        void shouldRejectTokenWhenEmailDoesNotMatchUserDetails() {
            String token = jwtService.generateToken(activeUser);

            User otherDomainUser = User.builder()
                    .id(43L)
                    .email("different@motorinsurance.com")
                    .role(UserRole.ADJUSTER)
                    .active(true)
                    .build();
            SecurityUser otherUser = new SecurityUser(otherDomainUser);

            assertFalse(jwtService.isTokenValid(token, otherUser));
        }

        @Test
        @DisplayName("Valid token rejected when user account is inactive")
        void shouldRejectTokenWhenUserIsInactive() {
            String token = jwtService.generateToken(activeUser);

            User inactiveDomainUser = User.builder()
                    .id(42L)
                    .email("adjuster@motorinsurance.com")
                    .role(UserRole.ADJUSTER)
                    .active(false)
                    .build();
            SecurityUser inactiveUser = new SecurityUser(inactiveDomainUser);

            assertFalse(jwtService.isTokenValid(token, inactiveUser));
        }

        @Test
        @DisplayName("4. Expired token throws ExpiredJwtException and fails validation")
        void shouldRejectExpiredToken() {
            Date pastExpiration = new Date(System.currentTimeMillis() - 10000L); // 10 seconds ago
            String expiredToken = jwtService.generateTokenWithExpiration(
                    Map.of("userId", 42L, "role", "ADJUSTER"),
                    "adjuster@motorinsurance.com",
                    pastExpiration
            );

            assertFalse(jwtService.validateToken(expiredToken));
            assertFalse(jwtService.isTokenValid(expiredToken, activeUser));
            assertTrue(jwtService.isTokenExpired(expiredToken));

            assertThrows(ExpiredJwtException.class, () -> jwtService.extractAllClaims(expiredToken));
        }

        @Test
        @DisplayName("5. Malformed token throws MalformedJwtException and fails validation")
        void shouldRejectMalformedToken() {
            String malformedToken = "invalid.token.structure";

            assertFalse(jwtService.validateToken(malformedToken));
            assertFalse(jwtService.isTokenValid(malformedToken, activeUser));

            assertThrows(MalformedJwtException.class, () -> jwtService.extractAllClaims(malformedToken));
        }

        @Test
        @DisplayName("6. Tampered token throws SignatureException and fails validation")
        void shouldRejectTamperedToken() {
            String token = jwtService.generateToken(activeUser);
            String[] parts = token.split("\\.");

            // Tamper with payload (second part)
            String tamperedPayload = parts[1] + "tamper";
            String tamperedToken = parts[0] + "." + tamperedPayload + "." + parts[2];

            assertFalse(jwtService.validateToken(tamperedToken));
            assertFalse(jwtService.isTokenValid(tamperedToken, activeUser));

            assertThrows(SignatureException.class, () -> jwtService.extractAllClaims(tamperedToken));
        }

        @Test
        @DisplayName("7. Missing or null token fails validation safely")
        void shouldRejectMissingOrNullToken() {
            assertFalse(jwtService.validateToken(null));
            assertFalse(jwtService.validateToken(""));
            assertFalse(jwtService.validateToken("   "));

            assertFalse(jwtService.isTokenValid(null, activeUser));
            assertFalse(jwtService.isTokenValid("", activeUser));

            assertThrows(IllegalArgumentException.class, () -> jwtService.extractAllClaims(null));
            assertThrows(IllegalArgumentException.class, () -> jwtService.extractAllClaims(""));
        }

        @Test
        @DisplayName("8. Token signed with a different key is rejected with SignatureException")
        void shouldRejectTokenSignedWithInvalidKey() {
            // Service configured with OTHER_SECRET
            JwtProperties otherProperties = new JwtProperties();
            otherProperties.setSecret(OTHER_SECRET);
            otherProperties.setExpirationMs(3600000L);
            otherProperties.setIssuer("motor-insurance-test");
            otherProperties.validate();

            JwtService otherJwtService = new JwtService(otherProperties, objectMapper);

            // Token generated with other service's key
            String tokenWithDifferentKey = otherJwtService.generateToken(activeUser);

            // Validation with our service must fail
            assertFalse(jwtService.validateToken(tokenWithDifferentKey));
            assertFalse(jwtService.isTokenValid(tokenWithDifferentKey, activeUser));
            assertThrows(SignatureException.class, () -> jwtService.extractAllClaims(tokenWithDifferentKey));
        }
    }

    @Nested
    @DisplayName("Configuration & Key Validation")
    class ConfigValidationTests {

        @Test
        @DisplayName("Rejects blank or missing secret key")
        void shouldRejectMissingSecret() {
            JwtProperties props = new JwtProperties();
            props.setSecret(null);

            assertThrows(IllegalStateException.class, props::validate);

            props.setSecret("   ");
            assertThrows(IllegalStateException.class, props::validate);
        }

        @Test
        @DisplayName("Rejects secret shorter than 32 bytes (256 bits) for HS256")
        void shouldRejectTooShortSecret() {
            JwtProperties props = new JwtProperties();
            props.setSecret("too-short-key-only-24-bytes!"); // 28 chars

            assertThrows(IllegalStateException.class, props::validate);
        }
    }
}
