package com.recipehub.config;

import com.recipehub.model.User;
import com.recipehub.repository.UserRepository;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;

/**
 * Loads user credentials and authorities by email address for Spring Security authentication.
 */
@Service
public class RecipeHubUserDetailsService implements UserDetailsService {

    private final UserRepository userRepository;

    public RecipeHubUserDetailsService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public UserDetails loadUserByUsername(String email) throws UsernameNotFoundException {
        if (email == null || email.trim().isEmpty()) {
            throw new UsernameNotFoundException("Authentication failed");
        }
        String normalizedEmail = email.trim().toLowerCase();
        User user = userRepository.findByEmail(normalizedEmail)
                .orElseThrow(() -> new UsernameNotFoundException("Authentication failed"));
        return new RecipeHubUserDetails(user);
    }
}
