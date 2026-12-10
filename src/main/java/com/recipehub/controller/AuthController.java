package com.recipehub.controller;

import com.recipehub.config.RecipeHubUserDetails;
import com.recipehub.config.SecurityUtils;
import com.recipehub.dto.AuthUserResponse;
import com.recipehub.dto.LoginRequest;
import com.recipehub.dto.RegisterRequest;
import com.recipehub.model.User;
import com.recipehub.service.UserService;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import org.springframework.http.ResponseEntity;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.web.authentication.logout.SecurityContextLogoutHandler;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.context.SecurityContextRepository;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * AuthController handles registration, login, logout, CSRF token retrieval,
 * and current-session user queries via Spring Security.
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final UserService userService;
    private final AuthenticationManager authenticationManager;
    private final SessionAuthenticationStrategy sessionAuthenticationStrategy;
    private final SessionRegistry sessionRegistry;
    private final SecurityContextRepository securityContextRepository =
            new HttpSessionSecurityContextRepository();

    public AuthController(UserService userService,
                          AuthenticationManager authenticationManager,
                          SessionAuthenticationStrategy sessionAuthenticationStrategy,
                          SessionRegistry sessionRegistry) {
        this.userService = userService;
        this.authenticationManager = authenticationManager;
        this.sessionAuthenticationStrategy = sessionAuthenticationStrategy;
        this.sessionRegistry = sessionRegistry;
    }

    /**
     * GET /api/auth/csrf
     * Exposes the CSRF token metadata for SPA clients.
     */
    @GetMapping("/csrf")
    public ResponseEntity<Map<String, String>> getCsrfToken(CsrfToken csrfToken) {
        return ResponseEntity.ok(Map.of(
                "token", csrfToken.getToken(),
                "headerName", csrfToken.getHeaderName(),
                "parameterName", csrfToken.getParameterName()
        ));
    }

    /**
     * POST /api/auth/register
     * Public registration endpoint. ADMIN role is strictly prohibited.
     */
    @PostMapping("/register")
    public ResponseEntity<AuthUserResponse> register(@RequestBody RegisterRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Registration payload is required");
        }
        User registeredUser = userService.registerPublic(
                request.getName(),
                request.getEmail(),
                request.getPassword(),
                request.getRole()
        );

        return ResponseEntity.ok(new AuthUserResponse(
                "User registered successfully",
                registeredUser.getId(),
                registeredUser.getName(),
                registeredUser.getEmail(),
                registeredUser.getRole()
        ));
    }

    /**
     * POST /api/auth/login
     * Authenticates credentials with Spring Security AuthenticationManager,
     * applies session fixation protection & concurrent session strategy,
     * and persists the SecurityContext in HttpSession.
     */
    @PostMapping("/login")
    public ResponseEntity<?> login(@RequestBody LoginRequest loginRequest,
                                   HttpServletRequest request,
                                   HttpServletResponse response) {
        if (loginRequest == null
                || loginRequest.getEmail() == null || loginRequest.getEmail().trim().isEmpty()
                || loginRequest.getPassword() == null || loginRequest.getPassword().isEmpty()) {
            return ResponseEntity.badRequest().body(Map.of("message", "Email and password are required"));
        }

        try {
            Authentication authToken = new UsernamePasswordAuthenticationToken(
                    loginRequest.getEmail().trim().toLowerCase(),
                    loginRequest.getPassword()
            );
            Authentication authenticated = authenticationManager.authenticate(authToken);

            // Ensure a session exists before running changeSessionId & concurrent-session strategies
            request.getSession(true);
            sessionAuthenticationStrategy.onAuthentication(authenticated, request, response);

            SecurityContext context = SecurityContextHolder.createEmptyContext();
            context.setAuthentication(authenticated);
            SecurityContextHolder.setContext(context);
            securityContextRepository.saveContext(context, request, response);

            RecipeHubUserDetails userDetails = (RecipeHubUserDetails) authenticated.getPrincipal();
            User user = userDetails.getUser();

            return ResponseEntity.ok(new AuthUserResponse(
                    "Login successful",
                    user.getId(),
                    user.getName(),
                    user.getEmail(),
                    user.getRole()
            ));
        } catch (BadCredentialsException e) {
            return ResponseEntity.status(401).body(Map.of("message", "Invalid email or password"));
        } catch (Exception e) {
            return ResponseEntity.status(401).body(Map.of("message", "Authentication failed"));
        }
    }

    /**
     * POST /api/auth/logout
     * Invalidates the session, clears SecurityContext, removes session registry entry,
     * and expires the session cookie.
     */
    @PostMapping("/logout")
    public ResponseEntity<Map<String, String>> logout(HttpServletRequest request, HttpServletResponse response) {
        HttpSession session = request.getSession(false);
        String sessionId = session != null ? session.getId() : null;

        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        new SecurityContextLogoutHandler().logout(request, response, auth);

        if (sessionId != null) {
            sessionRegistry.removeSessionInformation(sessionId);
        }

        Cookie expiredCookie = new Cookie("RECIPEHUB_SESSION", "");
        expiredCookie.setPath("/");
        expiredCookie.setHttpOnly(true);
        expiredCookie.setMaxAge(0);
        response.addCookie(expiredCookie);

        return ResponseEntity.ok(Map.of("message", "Logged out successfully"));
    }

    /**
     * GET /api/auth/current
     * Returns the currently authenticated user's profile or 401 if unauthenticated.
     */
    @GetMapping("/current")
    public ResponseEntity<?> getCurrentUser() {
        User user = SecurityUtils.getCurrentUser();
        if (user == null) {
            return ResponseEntity.status(401).body(Map.of("message", "No user is currently logged in"));
        }

        return ResponseEntity.ok(new AuthUserResponse(
                null,
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getRole()
        ));
    }
}
