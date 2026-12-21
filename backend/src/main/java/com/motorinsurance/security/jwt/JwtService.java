package com.motorinsurance.security.jwt;

import com.motorinsurance.security.SecurityUser;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Service;
import tools.jackson.databind.ObjectMapper;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.util.Date;
import java.util.Map;
import java.util.function.Function;

/**
 * Service responsible for JWT creation, parsing, claim extraction, and signature validation.
 *
 * Employs HMAC-SHA256 (HS256) signing with a secure secret key configured via app.jwt.secret.
 * Integrates natively with Jackson 3 without introducing legacy Jackson 2 dependencies.
 */
@Service
@Slf4j
public class JwtService {

    private final JwtProperties jwtProperties;
    private final Jackson3Serializer serializer;
    private final Jackson3Deserializer deserializer;

    public JwtService(JwtProperties jwtProperties, ObjectMapper objectMapper) {
        this.jwtProperties = jwtProperties;
        this.serializer = new Jackson3Serializer(objectMapper);
        this.deserializer = new Jackson3Deserializer(objectMapper);
    }

    /**
     * Generates a signed JWT access token for an authenticated SecurityUser.
     *
     * @param securityUser authenticated principal
     * @return compact URL-safe JWT string
     */
    public String generateToken(SecurityUser securityUser) {
        return generateToken(securityUser.getId(), securityUser.getEmail(), securityUser.getRole().name());
    }

    /**
     * Generates a signed JWT access token with user claims.
     *
     * @param userId unique database ID of the user
     * @param email user email address (used as subject)
     * @param role user role name (POLICYHOLDER, ADJUSTER, ADMIN)
     * @return compact URL-safe JWT string
     */
    public String generateToken(Long userId, String email, String role) {
        return generateToken(Map.of("userId", userId, "role", role), email);
    }

    /**
     * Generates a signed JWT token with custom claims, subject, issuer, issuedAt, and expiration.
     *
     * @param extraClaims map of additional claims
     * @param subject subject identifier (email)
     * @return compact URL-safe JWT string
     */
    public String generateToken(Map<String, Object> extraClaims, String subject) {
        long nowMillis = System.currentTimeMillis();
        Date issuedAt = new Date(nowMillis);
        Date expiration = new Date(nowMillis + jwtProperties.getExpirationMs());

        return Jwts.builder()
                .header().type("JWT").and()
                .claims(extraClaims)
                .subject(subject)
                .issuer(jwtProperties.getIssuer())
                .issuedAt(issuedAt)
                .expiration(expiration)
                .signWith(getSigningKey(), Jwts.SIG.HS256)
                .json(serializer)
                .compact();
    }

    /**
     * Generates a token with an explicit expiration for testing scenarios (e.g. expired tokens).
     *
     * @param extraClaims custom claims
     * @param subject email
     * @param expiration explicit expiration timestamp
     * @return compact JWT string
     */
    public String generateTokenWithExpiration(Map<String, Object> extraClaims, String subject, Date expiration) {
        long nowMillis = System.currentTimeMillis();
        Date issuedAt = new Date(nowMillis);

        return Jwts.builder()
                .header().type("JWT").and()
                .claims(extraClaims)
                .subject(subject)
                .issuer(jwtProperties.getIssuer())
                .issuedAt(issuedAt)
                .expiration(expiration)
                .signWith(getSigningKey(), Jwts.SIG.HS256)
                .json(serializer)
                .compact();
    }

    /**
     * Extracts the subject (email) claim from the token.
     */
    public String extractEmail(String token) {
        return extractClaim(token, Claims::getSubject);
    }

    /**
     * Extracts the database user ID claim from the token.
     */
    public Long extractUserId(String token) {
        Claims claims = extractAllClaims(token);
        Object userIdObj = claims.get("userId");
        if (userIdObj instanceof Number number) {
            return number.longValue();
        } else if (userIdObj instanceof String str) {
            return Long.parseLong(str);
        }
        return null;
    }

    /**
     * Extracts the role claim from the token.
     */
    public String extractRole(String token) {
        return extractClaim(token, claims -> claims.get("role", String.class));
    }

    /**
     * Extracts the expiration date claim from the token.
     */
    public Date extractExpiration(String token) {
        return extractClaim(token, Claims::getExpiration);
    }

    /**
     * Extracts the issuer claim from the token.
     */
    public String extractIssuer(String token) {
        return extractClaim(token, Claims::getIssuer);
    }

    /**
     * Extracts a single claim using the provided resolver function.
     */
    public <T> T extractClaim(String token, Function<Claims, T> claimsResolver) {
        final Claims claims = extractAllClaims(token);
        return claimsResolver.apply(claims);
    }

    /**
     * Parses and returns all claims from a signed JWT token.
     * Validates signature, issuer, and expiration.
     *
     * @param token compact JWT string
     * @return parsed Claims payload
     * @throws JwtException if the token is expired, tampered, or malformed
     */
    public Claims extractAllClaims(String token) {
        return Jwts.parser()
                .verifyWith(getSigningKey())
                .requireIssuer(jwtProperties.getIssuer())
                .json(deserializer)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }

    /**
     * Validates whether a token is valid, matches the user details, and has not expired.
     */
    public boolean isTokenValid(String token, UserDetails userDetails) {
        try {
            final String email = extractEmail(token);
            return email != null
                    && email.equalsIgnoreCase(userDetails.getUsername())
                    && !isTokenExpired(token)
                    && userDetails.isEnabled();
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("Token validation failed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Validates signature, issuer, and expiration without requiring UserDetails.
     */
    public boolean validateToken(String token) {
        try {
            extractAllClaims(token);
            return true;
        } catch (ExpiredJwtException e) {
            log.debug("JWT token is expired: {}", e.getMessage());
            return false;
        } catch (SignatureException e) {
            log.debug("JWT signature validation failed: {}", e.getMessage());
            return false;
        } catch (MalformedJwtException | UnsupportedJwtException | IllegalArgumentException e) {
            log.debug("JWT token is invalid/malformed: {}", e.getMessage());
            return false;
        }
    }

    /**
     * Checks if the token has expired.
     */
    public boolean isTokenExpired(String token) {
        try {
            return extractExpiration(token).before(new Date());
        } catch (ExpiredJwtException e) {
            return true;
        }
    }

    /**
     * Derives HMAC-SHA secret key from the configured secret.
     */
    public SecretKey getSigningKey() {
        String secret = jwtProperties.getSecret();
        if (secret == null || secret.trim().isEmpty()) {
            throw new IllegalStateException("JWT secret key is not configured");
        }
        byte[] keyBytes = secret.getBytes(StandardCharsets.UTF_8);
        return Keys.hmacShaKeyFor(keyBytes);
    }
}
