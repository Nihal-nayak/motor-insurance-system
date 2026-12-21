package com.motorinsurance.security.jwt;

import com.motorinsurance.security.CustomUserDetailsService;
import com.motorinsurance.security.SecurityUser;
import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.MalformedJwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * Unit tests for JwtAuthenticationFilter.
 */
@ExtendWith(MockitoExtension.class)
class JwtAuthenticationFilterTest {

    @Mock
    private JwtService jwtService;

    @Mock
    private CustomUserDetailsService userDetailsService;

    @Mock
    private FilterChain filterChain;

    @InjectMocks
    private JwtAuthenticationFilter jwtAuthenticationFilter;

    private MockHttpServletRequest request;
    private MockHttpServletResponse response;
    private SecurityUser activeSecurityUser;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();
        request = new MockHttpServletRequest();
        response = new MockHttpServletResponse();

        User user = User.builder()
                .id(10L)
                .email("adjuster@motorinsurance.com")
                .role(UserRole.ADJUSTER)
                .active(true)
                .build();
        activeSecurityUser = new SecurityUser(user);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("Proceeds without authentication when Authorization header is missing")
    void shouldProceedWhenAuthorizationHeaderIsMissing() throws ServletException, IOException {
        jwtAuthenticationFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
        verify(jwtService, never()).extractEmail(any());
    }

    @Test
    @DisplayName("Proceeds without authentication when Authorization header does not start with Bearer")
    void shouldProceedWhenAuthorizationHeaderIsNotBearer() throws ServletException, IOException {
        request.addHeader(HttpHeaders.AUTHORIZATION, "Basic dXNlcjpwYXNz");

        jwtAuthenticationFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
        verify(jwtService, never()).extractEmail(any());
    }

    @Test
    @DisplayName("Proceeds without authentication when Bearer token is empty")
    void shouldProceedWhenBearerTokenIsEmpty() throws ServletException, IOException {
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer   ");

        jwtAuthenticationFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
        verify(jwtService, never()).extractEmail(any());
    }

    @Test
    @DisplayName("Authenticates user and populates SecurityContext when token is valid and account is active")
    void shouldAuthenticateValidTokenAndActiveUser() throws ServletException, IOException {
        String token = "valid.jwt.token";
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        when(jwtService.extractEmail(token)).thenReturn("adjuster@motorinsurance.com");
        when(userDetailsService.loadUserByUsername("adjuster@motorinsurance.com")).thenReturn(activeSecurityUser);
        when(jwtService.isTokenValid(token, activeSecurityUser)).thenReturn(true);

        jwtAuthenticationFilter.doFilterInternal(request, response, filterChain);

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        assertNotNull(auth);
        assertTrue(auth.isAuthenticated());
        assertEquals("adjuster@motorinsurance.com", auth.getName());
        assertEquals(activeSecurityUser, auth.getPrincipal());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Rejects authentication when user account is inactive in the database")
    void shouldNotAuthenticateWhenUserIsInactive() throws ServletException, IOException {
        String token = "valid.jwt.token";
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        User inactiveUser = User.builder()
                .id(10L)
                .email("adjuster@motorinsurance.com")
                .role(UserRole.ADJUSTER)
                .active(false)
                .build();
        SecurityUser inactiveSecurityUser = new SecurityUser(inactiveUser);

        when(jwtService.extractEmail(token)).thenReturn("adjuster@motorinsurance.com");
        when(userDetailsService.loadUserByUsername("adjuster@motorinsurance.com")).thenReturn(inactiveSecurityUser);

        jwtAuthenticationFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Captures ExpiredJwtException and sets request attribute when token has expired")
    void shouldCaptureExpiredJwtException() throws ServletException, IOException {
        String token = "expired.jwt.token";
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        when(jwtService.extractEmail(token)).thenThrow(new ExpiredJwtException(null, null, "Token expired"));

        jwtAuthenticationFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        Object exceptionAttr = request.getAttribute(JwtAuthenticationFilter.JWT_EXCEPTION_ATTR);
        assertNotNull(exceptionAttr);
        assertTrue(exceptionAttr instanceof ExpiredJwtException);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Captures MalformedJwtException and sets request attribute when token is malformed")
    void shouldCaptureMalformedJwtException() throws ServletException, IOException {
        String token = "malformed.jwt.token";
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        when(jwtService.extractEmail(token)).thenThrow(new MalformedJwtException("Token malformed"));

        jwtAuthenticationFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        Object exceptionAttr = request.getAttribute(JwtAuthenticationFilter.JWT_EXCEPTION_ATTR);
        assertNotNull(exceptionAttr);
        assertTrue(exceptionAttr instanceof MalformedJwtException);
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Does not overwrite existing authentication if already authenticated")
    void shouldNotReAuthenticateIfAlreadyAuthenticated() throws ServletException, IOException {
        String token = "valid.jwt.token";
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        UsernamePasswordAuthenticationToken existingAuth =
                new UsernamePasswordAuthenticationToken("already-authenticated", null, activeSecurityUser.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(existingAuth);

        when(jwtService.extractEmail(token)).thenReturn("adjuster@motorinsurance.com");

        jwtAuthenticationFilter.doFilterInternal(request, response, filterChain);

        assertEquals(existingAuth, SecurityContextHolder.getContext().getAuthentication());
        verify(userDetailsService, never()).loadUserByUsername(any());
        verify(filterChain).doFilter(request, response);
    }

    @Test
    @DisplayName("Handles user not found safely when subject does not exist in database")
    void shouldHandleUserNotFoundSafely() throws ServletException, IOException {
        String token = "token.with.deleted.user";
        request.addHeader(HttpHeaders.AUTHORIZATION, "Bearer " + token);

        when(jwtService.extractEmail(token)).thenReturn("deleted@motorinsurance.com");
        when(userDetailsService.loadUserByUsername("deleted@motorinsurance.com"))
                .thenThrow(new UsernameNotFoundException("User not found"));

        jwtAuthenticationFilter.doFilterInternal(request, response, filterChain);

        assertNull(SecurityContextHolder.getContext().getAuthentication());
        assertNotNull(request.getAttribute(JwtAuthenticationFilter.JWT_EXCEPTION_ATTR));
        verify(filterChain).doFilter(request, response);
    }
}
