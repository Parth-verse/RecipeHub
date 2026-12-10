package com.recipehub.service;

import com.recipehub.exception.ConflictException;
import com.recipehub.exception.UnauthorizedActionException;
import com.recipehub.model.User;
import com.recipehub.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    private PasswordEncoder passwordEncoder;
    private UserService userService;

    @BeforeEach
    void setUp() {
        passwordEncoder = new BCryptPasswordEncoder();
        userService = new UserService(userRepository, passwordEncoder);
    }

    @Test
    void registerPublic_hashesPasswordAndAssignsExplorerByDefault() {
        when(userRepository.existsByEmail("alice@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User created = userService.registerPublic("Alice", "Alice@Example.com", "StrongPass123", null);

        assertEquals("alice@example.com", created.getEmail());
        assertEquals("EXPLORER", created.getRole());
        assertNotEquals("StrongPass123", created.getPassword());
        assertTrue(passwordEncoder.matches("StrongPass123", created.getPassword()));
    }

    @Test
    void registerPublic_allowsContributorRole() {
        when(userRepository.existsByEmail("chef@example.com")).thenReturn(false);
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        User created = userService.registerPublic("Chef Bob", "chef@example.com", "ChefPass123", "contributor");

        assertEquals("CONTRIBUTOR", created.getRole());
    }

    @Test
    void registerPublic_blocksAdminRegistration() {
        when(userRepository.existsByEmail("hacker@example.com")).thenReturn(false);

        assertThrows(UnauthorizedActionException.class, () ->
                userService.registerPublic("Hacker", "hacker@example.com", "Secret1234", "ADMIN"));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerPublic_rejectsUnsupportedRole() {
        when(userRepository.existsByEmail("user@example.com")).thenReturn(false);

        assertThrows(IllegalArgumentException.class, () ->
                userService.registerPublic("User", "user@example.com", "Secret1234", "SUPERUSER"));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerPublic_rejectsDuplicateEmail() {
        when(userRepository.existsByEmail("dup@example.com")).thenReturn(true);

        assertThrows(ConflictException.class, () ->
                userService.registerPublic("Dup", "dup@example.com", "Secret1234", "EXPLORER"));

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    void registerPublic_validatesShortPasswordAndBadEmail() {
        assertThrows(IllegalArgumentException.class, () ->
                userService.registerPublic("Alice", "not-an-email", "StrongPass123", "EXPLORER"));

        assertThrows(IllegalArgumentException.class, () ->
                userService.registerPublic("Alice", "alice@example.com", "short", "EXPLORER"));
    }

    @Test
    void createUserWithRole_provisionsAdminWithEncodedPassword() {
        when(userRepository.findByEmail("admin@recipehub.com")).thenReturn(java.util.Optional.empty());
        when(userRepository.save(any(User.class))).thenAnswer(inv -> inv.getArgument(0));

        userService.createUserWithRole("System Admin", "admin@recipehub.com", "AdminPass99!", "ADMIN");

        ArgumentCaptor<User> captor = ArgumentCaptor.forClass(User.class);
        verify(userRepository).save(captor.capture());
        User saved = captor.getValue();
        assertEquals("ADMIN", saved.getRole());
        assertTrue(passwordEncoder.matches("AdminPass99!", saved.getPassword()));
    }
}
