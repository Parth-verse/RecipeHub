package com.recipehub.service;

import com.recipehub.exception.ConflictException;
import com.recipehub.exception.UnauthorizedActionException;
import com.recipehub.model.User;
import com.recipehub.repository.UserRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * UserService contains business logic for user registration, lookup, and internal provisioning.
 */
@Service
public class UserService {

    private static final Pattern EMAIL_PATTERN =
            Pattern.compile("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public UserService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Registers a new user through public self-registration.
     * ADMIN role is strictly forbidden here and throws UnauthorizedActionException.
     */
    @Transactional
    public User registerPublic(String name, String email, String rawPassword, String roleHint) {
        if (name == null || name.trim().length() < 2 || name.trim().length() > 100) {
            throw new IllegalArgumentException("Name must be between 2 and 100 characters");
        }
        if (email == null || !EMAIL_PATTERN.matcher(email.trim()).matches()) {
            throw new IllegalArgumentException("Please provide a valid email address");
        }
        if (rawPassword == null || rawPassword.length() < 8 || rawPassword.length() > 100) {
            throw new IllegalArgumentException("Password must be between 8 and 100 characters");
        }

        String normalizedEmail = email.trim().toLowerCase();
        if (userRepository.existsByEmail(normalizedEmail)) {
            throw new ConflictException("This email address is already registered");
        }

        String assignedRole = resolvePublicRole(roleHint);
        String hashedPassword = passwordEncoder.encode(rawPassword);

        User user = new User(name.trim(), normalizedEmail, hashedPassword, assignedRole);
        return userRepository.save(user);
    }

    private String resolvePublicRole(String roleHint) {
        if (roleHint == null || roleHint.trim().isEmpty()) {
            return "EXPLORER";
        }
        String normalized = roleHint.trim().toUpperCase();
        if ("ADMIN".equals(normalized)) {
            throw new UnauthorizedActionException("Administrator registration is not allowed via public registration");
        }
        if ("EXPLORER".equals(normalized) || "CONTRIBUTOR".equals(normalized)) {
            return normalized;
        }
        throw new IllegalArgumentException("Invalid role specified. Allowed roles are EXPLORER or CONTRIBUTOR");
    }

    /**
     * Provisions a user with an explicit role (internal startup/admin tooling only).
     */
    @Transactional
    public User createUserWithRole(String name, String email, String rawPassword, String role) {
        if (email == null || email.trim().isEmpty()) {
            throw new IllegalArgumentException("Email is required");
        }
        String normalizedEmail = email.trim().toLowerCase();
        Optional<User> existing = userRepository.findByEmail(normalizedEmail);
        if (existing.isPresent()) {
            return existing.get();
        }
        String normalizedRole = role != null ? role.trim().toUpperCase() : "EXPLORER";
        if (!"ADMIN".equals(normalizedRole) && !"CONTRIBUTOR".equals(normalizedRole) && !"EXPLORER".equals(normalizedRole)) {
            throw new IllegalArgumentException("Unsupported role: " + role);
        }
        String hashedPassword = passwordEncoder.encode(rawPassword);
        User user = new User(name.trim(), normalizedEmail, hashedPassword, normalizedRole);
        return userRepository.save(user);
    }

    public Optional<User> findByEmail(String email) {
        if (email == null) {
            return Optional.empty();
        }
        return userRepository.findByEmail(email.trim().toLowerCase());
    }

    public Optional<User> findById(Long id) {
        return userRepository.findById(id);
    }

    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    public boolean existsAdminUser() {
        return userRepository.existsByRole("ADMIN");
    }
}
