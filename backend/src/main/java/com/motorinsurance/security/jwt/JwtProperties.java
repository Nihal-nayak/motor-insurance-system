package com.motorinsurance.security.jwt;

import jakarta.annotation.PostConstruct;
import lombok.Getter;
import lombok.Setter;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.nio.charset.StandardCharsets;

/**
 * Configuration properties for JWT issuance, signing, and validation.
 *
 * Properties are mapped from the 'app.jwt' prefix in application.yaml
 * or environment variables (e.g. JWT_SECRET).
 */
@Configuration
@ConfigurationProperties(prefix = "app.jwt")
@Getter
@Setter
@Slf4j
public class JwtProperties {

    /**
     * Secret signing key used for HMAC-SHA256 signature generation and verification.
     * Must be at least 256 bits (32 UTF-8 bytes) in length.
     * Configured via environment variable JWT_SECRET.
     */
    private String secret;

    /**
     * Access token lifetime in milliseconds.
     * Defaults to 86,400,000 ms (24 hours).
     */
    private long expirationMs = 86_400_000L;

    /**
     * Token issuer identifier included in the 'iss' claim.
     * Defaults to 'motor-insurance-platform'.
     */
    private String issuer = "motor-insurance-platform";

    /**
     * Validates that the configured secret meets HMAC-SHA256 security requirements.
     * Specifically, HS256 requires a minimum key length of 256 bits (32 bytes).
     *
     * Never logs the secret contents.
     */
    @PostConstruct
    public void validate() {
        if (secret == null || secret.trim().isEmpty()) {
            throw new IllegalStateException(
                    "JWT signing secret is missing. Configure 'app.jwt.secret' or set the 'JWT_SECRET' environment variable."
            );
        }

        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        if (keyBytes.length < 32) {
            throw new IllegalStateException(
                    "JWT signing secret is too short for HS256: minimum 32 bytes (256 bits) required, found " + keyBytes.length + " bytes"
            );
        }

        log.info("JWT configuration validated: issuer={}, expirationMs={}", issuer, expirationMs);
    }
}
