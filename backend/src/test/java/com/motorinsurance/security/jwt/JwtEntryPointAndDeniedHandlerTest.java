package com.motorinsurance.security.jwt;

import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.security.SignatureException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.InsufficientAuthenticationException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for JwtAuthenticationEntryPoint (HTTP 401) and JwtAccessDeniedHandler (HTTP 403).
 */
class JwtEntryPointAndDeniedHandlerTest {

    private ObjectMapper objectMapper;
    private JwtAuthenticationEntryPoint entryPoint;
    private JwtAccessDeniedHandler accessDeniedHandler;
    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        entryPoint = new JwtAuthenticationEntryPoint(objectMapper);
        accessDeniedHandler = new JwtAccessDeniedHandler(objectMapper);
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();
    }

    @Test
    @DisplayName("EntryPoint returns 401 with standard unauthorized message when token is missing")
    void shouldReturn401ForMissingToken() throws IOException {
        request.setRequestURI("/api/claims/CLM-1001/evidence");

        entryPoint.commence(request, response, new InsufficientAuthenticationException("Full authentication required"));

        assertEquals(401, response.getStatus());
        assertEquals("application/json", response.getContentType());

        JsonNode json = objectMapper.readTree(response.getContentAsByteArray());
        assertEquals(401, json.get("status").asInt());
        assertEquals("Unauthorized", json.get("error").asText());
        assertEquals("Full authentication is required to access this resource", json.get("message").asText());
        assertEquals("/api/claims/CLM-1001/evidence", json.get("path").asText());
        assertNotNull(json.get("timestamp"));
    }

    @Test
    @DisplayName("EntryPoint returns 401 with expired message when token has expired")
    void shouldReturn401ForExpiredToken() throws IOException {
        request.setRequestURI("/api/claims/CLM-1001/assessments");
        request.setAttribute(JwtAuthenticationFilter.JWT_EXCEPTION_ATTR, new ExpiredJwtException(null, null, "Expired"));

        entryPoint.commence(request, response, new InsufficientAuthenticationException("Expired"));

        assertEquals(401, response.getStatus());
        JsonNode json = objectMapper.readTree(response.getContentAsByteArray());
        assertEquals(401, json.get("status").asInt());
        assertEquals("JWT token has expired", json.get("message").asText());
    }

    @Test
    @DisplayName("EntryPoint returns 401 with invalid signature message when token was tampered")
    void shouldReturn401ForTamperedToken() throws IOException {
        request.setRequestURI("/api/claims/CLM-1001/assessments");
        request.setAttribute(JwtAuthenticationFilter.JWT_EXCEPTION_ATTR, new SignatureException("Tampered signature"));

        entryPoint.commence(request, response, new InsufficientAuthenticationException("Bad signature"));

        assertEquals(401, response.getStatus());
        JsonNode json = objectMapper.readTree(response.getContentAsByteArray());
        assertEquals("JWT signature is invalid or tampered", json.get("message").asText());
    }

    @Test
    @DisplayName("EntryPoint returns 401 with malformed token message when token structure is invalid")
    void shouldReturn401ForMalformedToken() throws IOException {
        request.setRequestURI("/api/claims/CLM-1001/assessments");
        request.setAttribute(JwtAuthenticationFilter.JWT_EXCEPTION_ATTR, new MalformedJwtException("Malformed"));

        entryPoint.commence(request, response, new InsufficientAuthenticationException("Malformed"));

        assertEquals(401, response.getStatus());
        JsonNode json = objectMapper.readTree(response.getContentAsByteArray());
        assertEquals("JWT token is malformed", json.get("message").asText());
    }

    @Test
    @DisplayName("AccessDeniedHandler returns 403 Forbidden with structured JSON error payload")
    void shouldReturn403ForAccessDenied() throws IOException {
        request.setRequestURI("/api/claims/CLM-1001/adjuster");

        accessDeniedHandler.handle(request, response, new AccessDeniedException("Access is denied"));

        assertEquals(403, response.getStatus());
        assertEquals("application/json", response.getContentType());

        JsonNode json = objectMapper.readTree(response.getContentAsByteArray());
        assertEquals(403, json.get("status").asInt());
        assertEquals("Forbidden", json.get("error").asText());
        assertEquals("Access denied: insufficient permissions", json.get("message").asText());
        assertEquals("/api/claims/CLM-1001/adjuster", json.get("path").asText());
        assertNotNull(json.get("timestamp"));
    }
}
