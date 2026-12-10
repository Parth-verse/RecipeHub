package com.recipehub.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.core.session.SessionRegistry;
import org.springframework.security.core.session.SessionRegistryImpl;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.session.ChangeSessionIdAuthenticationStrategy;
import org.springframework.security.web.authentication.session.CompositeSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.ConcurrentSessionControlAuthenticationStrategy;
import org.springframework.security.web.authentication.session.RegisterSessionAuthenticationStrategy;
import org.springframework.security.web.authentication.session.SessionAuthenticationStrategy;
import org.springframework.security.web.csrf.CsrfFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;
import org.springframework.security.web.session.HttpSessionEventPublisher;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * Central Spring Security configuration for RecipeHub.
 * Enforces session-based authentication, BCrypt password hashing,
 * CSRF protection via XSRF-TOKEN cookie/header, session fixation protection,
 * and strict URL + method-level role-based access control.
 */
@Configuration
@EnableWebSecurity
@EnableMethodSecurity
public class SecurityConfig {

    private final RecipeHubUserDetailsService userDetailsService;
    private final ObjectMapper objectMapper;

    public SecurityConfig(RecipeHubUserDetailsService userDetailsService,
                          ObjectMapper objectMapper) {
        this.userDetailsService = userDetailsService;
        this.objectMapper = objectMapper;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public DaoAuthenticationProvider authenticationProvider() {
        DaoAuthenticationProvider provider = new DaoAuthenticationProvider();
        provider.setUserDetailsService(userDetailsService);
        provider.setPasswordEncoder(passwordEncoder());
        return provider;
    }

    @Bean
    public AuthenticationManager authenticationManager(
            AuthenticationConfiguration authConfig) throws Exception {
        return authConfig.getAuthenticationManager();
    }

    @Bean
    public SessionRegistry sessionRegistry() {
        return new SessionRegistryImpl();
    }

    @Bean
    public HttpSessionEventPublisher httpSessionEventPublisher() {
        return new HttpSessionEventPublisher();
    }

    /**
     * Explicit SessionAuthenticationStrategy used by AuthController.login()
     * to enforce session fixation protection (changeSessionId) and concurrent session limits.
     */
    @Bean
    public SessionAuthenticationStrategy sessionAuthenticationStrategy(SessionRegistry sessionRegistry) {
        ConcurrentSessionControlAuthenticationStrategy concurrentStrategy =
                new ConcurrentSessionControlAuthenticationStrategy(sessionRegistry);
        concurrentStrategy.setMaximumSessions(1);
        concurrentStrategy.setExceptionIfMaximumExceeded(false);

        return new CompositeSessionAuthenticationStrategy(List.of(
                concurrentStrategy,
                new ChangeSessionIdAuthenticationStrategy(),
                new RegisterSessionAuthenticationStrategy(sessionRegistry)
        ));
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http,
                                                   SessionRegistry sessionRegistry) throws Exception {
        CookieCsrfTokenRepository csrfRepository = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepository.setCookiePath("/");
        CsrfTokenRequestAttributeHandler requestHandler = new CsrfTokenRequestAttributeHandler();

        http
            .csrf(csrf -> csrf
                .csrfTokenRepository(csrfRepository)
                .csrfTokenRequestHandler(requestHandler)
            )
            .addFilterAfter(new CsrfCookieFilter(), CsrfFilter.class)

            .authorizeHttpRequests(auth -> auth
                // Public frontend pages and assets
                .requestMatchers(
                    "/", "/index.html", "/login.html", "/register.html",
                    "/recipes.html", "/recipe-details.html",
                    "/css/**", "/js/**", "/favicon.ico"
                ).permitAll()

                // Role-protected frontend HTML pages
                .requestMatchers("/admin.html").hasRole("ADMIN")
                .requestMatchers("/add-recipe.html", "/my-recipes.html").hasAnyRole("CONTRIBUTOR", "ADMIN")
                .requestMatchers("/saved-recipes.html").authenticated()

                // Public authentication & CSRF endpoints
                .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/login").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/auth/current", "/api/auth/csrf").permitAll()
                .requestMatchers(HttpMethod.POST, "/api/auth/logout").authenticated()

                // Protected recipe management endpoints (must appear before /api/recipes/*)
                .requestMatchers(HttpMethod.GET, "/api/recipes/my").hasAnyRole("CONTRIBUTOR", "ADMIN")
                .requestMatchers(HttpMethod.POST, "/api/recipes").hasAnyRole("CONTRIBUTOR", "ADMIN")
                .requestMatchers(HttpMethod.PUT, "/api/recipes/*").hasAnyRole("CONTRIBUTOR", "ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/recipes/*").hasAnyRole("CONTRIBUTOR", "ADMIN")

                // Public read-only recipe & review browsing
                .requestMatchers(HttpMethod.GET, "/api/recipes/*/is-saved").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/recipes/*/reviews").permitAll()
                .requestMatchers(HttpMethod.GET, "/api/recipes", "/api/recipes/trending", "/api/recipes/categories/stats", "/api/recipes/*").permitAll()

                // Reviews and saved recipes (any authenticated role: EXPLORER, CONTRIBUTOR, ADMIN)
                .requestMatchers(HttpMethod.POST, "/api/recipes/*/reviews").hasAnyRole("EXPLORER", "CONTRIBUTOR", "ADMIN")
                .requestMatchers(HttpMethod.DELETE, "/api/reviews/*").hasAnyRole("EXPLORER", "CONTRIBUTOR", "ADMIN")
                .requestMatchers("/api/recipes/*/save", "/api/saved-recipes").hasAnyRole("EXPLORER", "CONTRIBUTOR", "ADMIN")

                // Admin-only moderation & analytics endpoints
                .requestMatchers("/api/admin/**").hasRole("ADMIN")

                .anyRequest().authenticated()
            )

            .sessionManagement(session -> session
                .sessionFixation().changeSessionId()
                .maximumSessions(1)
                    .sessionRegistry(sessionRegistry)
                    .expiredSessionStrategy(event -> {
                        HttpServletRequest req = event.getRequest();
                        HttpServletResponse res = event.getResponse();
                        if (isBrowserHtmlRequest(req)) {
                            res.sendRedirect("/login.html?expired=true");
                            return;
                        }
                        writeJsonError(res, HttpStatus.UNAUTHORIZED,
                                "Session expired due to a new login. Please log in again.");
                    })
            )

            .exceptionHandling(ex -> ex
                .authenticationEntryPoint((request, response, authException) -> {
                    if (isBrowserHtmlRequest(request)) {
                        response.sendRedirect("/login.html");
                        return;
                    }
                    writeJsonError(response, HttpStatus.UNAUTHORIZED,
                            "Authentication required. Please log in.");
                })
                .accessDeniedHandler((request, response, accessDeniedException) -> {
                    if (isBrowserHtmlRequest(request)) {
                        response.sendRedirect("/index.html");
                        return;
                    }
                    writeJsonError(response, HttpStatus.FORBIDDEN,
                            "Access denied. You do not have permission to perform this action.");
                })
            )

            .formLogin(form -> form.disable())
            .httpBasic(basic -> basic.disable())
            .authenticationProvider(authenticationProvider());

        return http.build();
    }

    private boolean isBrowserHtmlRequest(HttpServletRequest request) {
        String accept = request.getHeader("Accept");
        return accept != null
                && accept.contains("text/html")
                && !request.getRequestURI().startsWith("/api/");
    }

    private void writeJsonError(HttpServletResponse response,
                                HttpStatus status,
                                String message) throws IOException {
        response.setStatus(status.value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(),
                Map.of("status", status.value(), "message", message));
    }
}
