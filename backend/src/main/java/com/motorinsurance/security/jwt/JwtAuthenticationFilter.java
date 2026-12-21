package com.motorinsurance.security.jwt;

import com.motorinsurance.security.CustomUserDetailsService;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

/**
 * Filter that intercepts incoming HTTP requests to validate Bearer JWT tokens.
 *
 * Responsibilities:
 * 1. Checks for the Authorization header with "Bearer " prefix.
 * 2. Extracts and validates the token signature, issuer, and expiration.
 * 3. Loads the user from MySQL database via CustomUserDetailsService.
 * 4. Verifies the user account is active.
 * 5. Populates SecurityContextHolder with an authenticated UsernamePasswordAuthenticationToken.
 * 6. Never trusts client-supplied roles or identity; database is the sole authority.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    public static final String JWT_EXCEPTION_ATTR = "JWT_EXCEPTION";

    private final JwtService jwtService;
    private final CustomUserDetailsService userDetailsService;

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain) throws ServletException, IOException {

        final String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);

        // 1. Verify presence and prefix of Authorization header
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        final String jwt = authHeader.substring(7).trim();
        if (jwt.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            // 2. Extract subject (user email) from the token
            final String userEmail = jwtService.extractEmail(jwt);

            // 3. Avoid re-authenticating if already authenticated in this security context
            if (userEmail != null && SecurityContextHolder.getContext().getAuthentication() == null) {
                // 4. Load the user from database to ensure current state and authorities
                UserDetails userDetails = userDetailsService.loadUserByUsername(userEmail);

                // 5. Confirm account is active and token matches user details
                if (userDetails.isEnabled() && jwtService.isTokenValid(jwt, userDetails)) {
                    UsernamePasswordAuthenticationToken authToken =
                            new UsernamePasswordAuthenticationToken(
                                    userDetails,
                                    null,
                                    userDetails.getAuthorities()
                            );
                    authToken.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));

                    // 6. Populate SecurityContextHolder
                    SecurityContextHolder.getContext().setAuthentication(authToken);
                    log.debug("Successfully authenticated {} via JWT", userEmail);
                } else if (!userDetails.isEnabled()) {
                    log.warn("Blocked JWT authentication for inactive account: {}", userEmail);
                }
            }
        } catch (ExpiredJwtException e) {
            log.warn("JWT token has expired: {}", e.getMessage());
            request.setAttribute(JWT_EXCEPTION_ATTR, e);
        } catch (JwtException | IllegalArgumentException e) {
            log.warn("Invalid JWT token: {}", e.getMessage());
            request.setAttribute(JWT_EXCEPTION_ATTR, e);
        } catch (UsernameNotFoundException e) {
            log.warn("User referenced in JWT not found: {}", e.getMessage());
            request.setAttribute(JWT_EXCEPTION_ATTR, e);
        }

        filterChain.doFilter(request, response);
    }
}
