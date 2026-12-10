package com.recipehub.config;

import com.recipehub.model.User;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;

import java.util.Collection;
import java.util.List;
import java.util.Objects;

/**
 * RecipeHubUserDetails wraps the application's User entity into Spring Security's
 * UserDetails interface, allowing Spring Security to manage authentication and
 * authorization using the existing User model.
 *
 * Role convention: roles are stored as "ADMIN", "CONTRIBUTOR", "EXPLORER" in the database.
 * Spring Security expects role authorities prefixed with "ROLE_" (e.g. "ROLE_ADMIN").
 * hasRole("ADMIN") internally checks for "ROLE_ADMIN".
 */
public class RecipeHubUserDetails implements UserDetails {

    private final User user;

    public RecipeHubUserDetails(User user) {
        this.user = user;
    }

    /**
     * Returns the GrantedAuthority list for this user.
     * Converts stored role (e.g. "ADMIN") to "ROLE_ADMIN" for Spring Security.
     */
    @Override
    public Collection<? extends GrantedAuthority> getAuthorities() {
        String role = user.getRole();
        if (role == null || role.isBlank()) {
            role = "EXPLORER";
        }
        return List.of(new SimpleGrantedAuthority("ROLE_" + role.toUpperCase()));
    }

    @Override
    public String getPassword() {
        return user.getPassword();
    }

    /** Username used by Spring Security is the user's email address. */
    @Override
    public String getUsername() {
        return user.getEmail();
    }

    @Override
    public boolean isAccountNonExpired() {
        return true;
    }

    @Override
    public boolean isAccountNonLocked() {
        return true;
    }

    @Override
    public boolean isCredentialsNonExpired() {
        return true;
    }

    @Override
    public boolean isEnabled() {
        return true;
    }

    /**
     * Provides access to the underlying User entity for controllers and services
     * that need user metadata (ID, name, role) beyond what UserDetails exposes.
     */
    public User getUser() {
        return user;
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof RecipeHubUserDetails other)) return false;
        String email = getUsername();
        String otherEmail = other.getUsername();
        return email != null && otherEmail != null && email.equalsIgnoreCase(otherEmail);
    }

    @Override
    public int hashCode() {
        String email = getUsername();
        return Objects.hash(email != null ? email.toLowerCase() : null);
    }
}
