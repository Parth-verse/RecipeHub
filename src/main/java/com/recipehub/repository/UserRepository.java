package com.recipehub.repository;

import com.recipehub.model.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * UserRepository provides database CRUD operations for the User entity.
 * Inherits standard methods like save(), findById(), findAll(), delete() from JpaRepository.
 */
@Repository
public interface UserRepository extends JpaRepository<User, Long> {

    // Finds a user by their email address (used as the login username)
    Optional<User> findByEmail(String email);

    // Checks if an email is already registered in the database
    boolean existsByEmail(String email);

    // Checks if any user with the given role exists (used by admin provisioning)
    boolean existsByRole(String role);
}
