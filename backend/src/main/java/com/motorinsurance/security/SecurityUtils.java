package com.motorinsurance.security;

import com.motorinsurance.user.enums.UserRole;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

/**
 * Utility class to securely resolve the currently authenticated user's identity
 * from the Spring SecurityContextHolder.
 *
 * Prevents relying on request parameters, query strings, or unverified headers.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    /**
     * Retrieves the optional SecurityUser principal from the current security context.
     *
     * @return Optional containing the SecurityUser if authenticated, empty otherwise
     */
    public static Optional<SecurityUser> getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }

        Object principal = authentication.getPrincipal();
        if (principal instanceof SecurityUser securityUser) {
            return Optional.of(securityUser);
        }

        return Optional.empty();
    }

    /**
     * Retrieves the authenticated SecurityUser, throwing AccessDeniedException if not present.
     *
     * @return the authenticated SecurityUser
     * @throws AccessDeniedException if no authenticated user is present in context
     */
    public static SecurityUser getRequiredCurrentUser() {
        return getCurrentUser()
                .orElseThrow(() -> new AccessDeniedException("User is not authenticated"));
    }

    /**
     * Retrieves the database user ID of the currently authenticated user.
     *
     * @return user ID from database
     */
    public static Long getCurrentUserId() {
        return getRequiredCurrentUser().getId();
    }

    /**
     * Retrieves the email address of the currently authenticated user.
     *
     * @return authenticated user email
     */
    public static String getCurrentUserEmail() {
        return getRequiredCurrentUser().getEmail();
    }

    /**
     * Retrieves the UserRole of the currently authenticated user.
     *
     * @return authenticated user role
     */
    public static UserRole getCurrentUserRole() {
        return getRequiredCurrentUser().getRole();
    }
}
