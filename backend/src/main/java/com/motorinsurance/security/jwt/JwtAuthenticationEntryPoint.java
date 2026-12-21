package com.motorinsurance.security.jwt;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.SignatureException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Custom AuthenticationEntryPoint invoked when an unauthenticated user attempts
 * to access a protected REST endpoint.
 *
 * Returns a standardized HTTP 401 Unauthorized response in JSON format.
 */
@Component
@Slf4j
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final ObjectMapper objectMapper;

    public JwtAuthenticationEntryPoint(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public void commence(
            HttpServletRequest request,
            HttpServletResponse response,
            AuthenticationException authException) throws IOException {

        log.warn("Unauthorized access to URI {}: {}", request.getRequestURI(), authException.getMessage());

        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);

        // Determine specific reason if captured during JWT processing
        Object jwtEx = request.getAttribute(JwtAuthenticationFilter.JWT_EXCEPTION_ATTR);
        String message = "Full authentication is required to access this resource";

        if (jwtEx instanceof ExpiredJwtException) {
            message = "JWT token has expired";
        } else if (jwtEx instanceof SignatureException) {
            message = "JWT signature is invalid or tampered";
        } else if (jwtEx instanceof MalformedJwtException) {
            message = "JWT token is malformed";
        } else if (jwtEx instanceof UnsupportedJwtException) {
            message = "JWT token format is unsupported";
        } else if (jwtEx instanceof JwtException) {
            message = "Invalid JWT token";
        }

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("timestamp", LocalDateTime.now().toString());
        body.put("status", HttpServletResponse.SC_UNAUTHORIZED);
        body.put("error", "Unauthorized");
        body.put("message", message);
        body.put("path", request.getRequestURI());

        objectMapper.writeValue(response.getOutputStream(), body);
    }
}
