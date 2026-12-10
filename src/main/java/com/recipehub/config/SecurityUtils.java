package com.recipehub.config;

import com.recipehub.model.User;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * SecurityUtils provides a central helper for retrieving the currently
 * authenticated user from Spring Security's SecurityContextHolder.
 *
 * Controllers call SecurityUtils.getCurrentUser() instead of reading the
 * legacy loggedInUser HttpSession attribute. This ensures that all user
 * identity resolution goes through Spring Security's authoritative context,
 * preventing any bypass of the security filter chain.
 */
public final class SecurityUtils {

    private SecurityUtils() {
        // Utility class — not instantiable
    }

    /**
     * Returns the User entity for the currently authenticated principal,
     * or null if no authenticated user is present in the SecurityContext.
     *
     * Usage in controllers:
     *   User currentUser = SecurityUtils.getCurrentUser();
     *   if (currentUser == null) { return 401; }
     *
     * Note: Spring Security's filter chain already enforces authentication
     * on protected endpoints before the controller is reached. The null
     * check in controllers is a defence-in-depth layer for public endpoints
     * that need conditional behavior based on authentication state.
     */
    public static User getCurrentUser() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return null;
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof RecipeHubUserDetails) {
            return ((RecipeHubUserDetails) principal).getUser();
        }
        return null;
    }

    /**
     * Returns true if the current user has the specified role (without ROLE_ prefix).
     * Example: SecurityUtils.hasRole("ADMIN")
     */
    public static boolean hasRole(String role) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) return false;
        return authentication.getAuthorities().stream()
                .anyMatch(a -> a.getAuthority().equals("ROLE_" + role.toUpperCase()));
    }
}
