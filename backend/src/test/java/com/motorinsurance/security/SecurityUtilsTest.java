package com.motorinsurance.security;

import com.motorinsurance.user.entity.User;
import com.motorinsurance.user.enums.UserRole;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Unit tests for SecurityUtils.
 *
 * Verifies:
 * 1. Safe extraction of database user ID, email, and role from SecurityContext.
 * 2. Proper handling when no authenticated principal is in context.
 */
class SecurityUtilsTest {

    private SecurityUser sampleSecurityUser;

    @BeforeEach
    void setUp() {
        SecurityContextHolder.clearContext();

        User user = User.builder()
                .id(77L)
                .email("adjuster.lead@insurance.com")
                .role(UserRole.ADJUSTER)
                .active(true)
                .build();
        sampleSecurityUser = new SecurityUser(user);
    }

    @AfterEach
    void tearDown() {
        SecurityContextHolder.clearContext();
    }

    @Test
    @DisplayName("12. Resolves authenticated user identity correctly from SecurityContext")
    void shouldExtractAuthenticatedUserIdentity() {
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(sampleSecurityUser, null, sampleSecurityUser.getAuthorities());
        SecurityContextHolder.getContext().setAuthentication(auth);

        Optional<SecurityUser> currentUser = SecurityUtils.getCurrentUser();
        assertTrue(currentUser.isPresent());
        assertEquals(77L, SecurityUtils.getCurrentUserId());
        assertEquals("adjuster.lead@insurance.com", SecurityUtils.getCurrentUserEmail());
        assertEquals(UserRole.ADJUSTER, SecurityUtils.getCurrentUserRole());
    }

    @Test
    @DisplayName("Returns empty optional and throws AccessDeniedException when unauthenticated")
    void shouldHandleUnauthenticatedContextSafely() {
        Optional<SecurityUser> currentUser = SecurityUtils.getCurrentUser();
        assertFalse(currentUser.isPresent());

        assertThrows(AccessDeniedException.class, SecurityUtils::getRequiredCurrentUser);
        assertThrows(AccessDeniedException.class, SecurityUtils::getCurrentUserId);
        assertThrows(AccessDeniedException.class, SecurityUtils::getCurrentUserEmail);
        assertThrows(AccessDeniedException.class, SecurityUtils::getCurrentUserRole);
    }
}
