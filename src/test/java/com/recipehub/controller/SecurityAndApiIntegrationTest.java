package com.recipehub.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.recipehub.model.Recipe;
import com.recipehub.model.User;
import com.recipehub.repository.RecipeRepository;
import com.recipehub.repository.ReviewRepository;
import com.recipehub.repository.SavedRecipeRepository;
import com.recipehub.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class SecurityAndApiIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RecipeRepository recipeRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private SavedRecipeRepository savedRecipeRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private User admin;
    private User contributor1;
    private User contributor2;
    private User explorer;
    private Recipe approvedRecipe;
    private Recipe pendingRecipe;

    private static RequestPostProcessor xsrf() {
        return request -> {
            String token = "test-xsrf-token-value";
            request.setCookies(new Cookie("XSRF-TOKEN", token));
            request.addHeader("X-XSRF-TOKEN", token);
            return request;
        };
    }

    @BeforeEach
    void setUp() {
        savedRecipeRepository.deleteAll();
        reviewRepository.deleteAll();
        recipeRepository.deleteAll();
        userRepository.deleteAll();

        admin = userRepository.save(new User(
                "Admin User", "admin@recipehub.test", passwordEncoder.encode("AdminPass123!"), "ADMIN"));
        contributor1 = userRepository.save(new User(
                "Chef One", "chef1@recipehub.test", passwordEncoder.encode("ChefPass123!"), "CONTRIBUTOR"));
        contributor2 = userRepository.save(new User(
                "Chef Two", "chef2@recipehub.test", passwordEncoder.encode("ChefPass123!"), "CONTRIBUTOR"));
        explorer = userRepository.save(new User(
                "Alice Explorer", "alice@recipehub.test", passwordEncoder.encode("AlicePass123!"), "EXPLORER"));

        approvedRecipe = recipeRepository.save(new Recipe(
                "Veg Biryani", "Fragrant spiced rice", "Basmati rice, Veggies, Spices",
                "Cook rice and layer with spiced veggies.", null, "Rice", "APPROVED",
                contributor1.getId(), contributor1.getName()));

        pendingRecipe = recipeRepository.save(new Recipe(
                "Pending Paneer", "Pending moderation", "Paneer, Spices",
                "Simmer in gravy.", null, "Curry", "PENDING",
                contributor1.getId(), contributor1.getName()));
    }

    // -------------------------------------------------------------------------
    // Authentication, Password Hashing, Session Fixation, CSRF & Logout Tests
    // -------------------------------------------------------------------------

    @Test
    void registration_hashesPasswordWithBCryptAndBlocksAdminSelfRegistration() throws Exception {
        // Attempt to register with ADMIN role must be rejected
        String adminAttempt = """
                {"name":"Malicious","email":"evil@test.com","password":"Password123!","role":"ADMIN"}
                """;
        mockMvc.perform(post("/api/auth/register")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(adminAttempt))
                .andExpect(status().isForbidden());

        assertTrue(userRepository.findByEmail("evil@test.com").isEmpty());

        // Valid EXPLORER registration succeeds and stores BCrypt hash
        String validExplorer = """
                {"name":"New User","email":"newuser@test.com","password":"Password123!","role":"EXPLORER"}
                """;
        mockMvc.perform(post("/api/auth/register")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validExplorer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.role").value("EXPLORER"))
                .andExpect(jsonPath("$.password").doesNotExist());

        User savedUser = userRepository.findByEmail("newuser@test.com").orElseThrow();
        assertNotEquals("Password123!", savedUser.getPassword());
        assertTrue(savedUser.getPassword().startsWith("$2"));
        assertTrue(passwordEncoder.matches("Password123!", savedUser.getPassword()));
    }

    @Test
    void csrfProtection_blocksMissingAndInvalidTokensAcrossPostPutDelete() throws Exception {
        var chefPrincipal = user(new com.recipehub.config.RecipeHubUserDetails(contributor1));
        var adminPrincipal = user(new com.recipehub.config.RecipeHubUserDetails(admin));

        // Missing CSRF token on POST, PUT, DELETE -> 403 Forbidden
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@recipehub.test\",\"password\":\"AlicePass123!\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/admin/recipes/" + pendingRecipe.getId() + "/approve")
                        .with(adminPrincipal))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/recipes/" + approvedRecipe.getId())
                        .with(chefPrincipal))
                .andExpect(status().isForbidden());

        // Mismatched / invalid X-XSRF-TOKEN header on POST, PUT, DELETE -> 403 Forbidden
        mockMvc.perform(post("/api/recipes")
                        .with(chefPrincipal)
                        .cookie(new Cookie("XSRF-TOKEN", "expected-token"))
                        .header("X-XSRF-TOKEN", "wrong-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Test\",\"ingredients\":\"A\",\"instructions\":\"B\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/recipes/" + approvedRecipe.getId())
                        .with(chefPrincipal)
                        .cookie(new Cookie("XSRF-TOKEN", "expected-token"))
                        .header("X-XSRF-TOKEN", "wrong-token")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Test\",\"ingredients\":\"A\",\"instructions\":\"B\"}"))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/recipes/" + approvedRecipe.getId())
                        .with(chefPrincipal)
                        .cookie(new Cookie("XSRF-TOKEN", "expected-token"))
                        .header("X-XSRF-TOKEN", "wrong-token"))
                .andExpect(status().isForbidden());
    }

    @Test
    void concurrentSessionLimit_expiresOlderSessionForSameUser() throws Exception {
        String loginBody = """
                {"email":"alice@recipehub.test","password":"AlicePass123!"}
                """;

        MvcResult firstLogin = mockMvc.perform(post("/api/auth/login")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession firstSession = (MockHttpSession) firstLogin.getRequest().getSession(false);
        assertNotNull(firstSession);

        // Second login for same user should expire firstSession (maximumSessions = 1)
        MvcResult secondLogin = mockMvc.perform(post("/api/auth/login")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andReturn();
        MockHttpSession secondSession = (MockHttpSession) secondLogin.getRequest().getSession(false);
        assertNotNull(secondSession);
        assertNotEquals(firstSession.getId(), secondSession.getId());

        // First session is rejected with 401 JSON by ConcurrentSessionFilter
        mockMvc.perform(get("/api/saved-recipes").session(firstSession))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        // Second (active) session remains valid
        mockMvc.perform(get("/api/saved-recipes").session(secondSession))
                .andExpect(status().isOk());
    }

    @Test
    void login_rotatesSessionIdAndSupportsAuthenticatedRequestsAndLogout() throws Exception {
        MockHttpSession preLoginSession = new MockHttpSession();
        String originalSessionId = preLoginSession.getId();

        String loginBody = """
                {"email":"alice@recipehub.test","password":"AlicePass123!"}
                """;

        MvcResult loginResult = mockMvc.perform(post("/api/auth/login")
                        .session(preLoginSession)
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(loginBody))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@recipehub.test"))
                .andExpect(jsonPath("$.role").value("EXPLORER"))
                .andReturn();

        MockHttpSession postLoginSession = (MockHttpSession) loginResult.getRequest().getSession(false);
        assertNotNull(postLoginSession);
        assertNotEquals(originalSessionId, postLoginSession.getId(), "Session ID must rotate on login");

        // Authenticated session can retrieve /api/auth/current
        mockMvc.perform(get("/api/auth/current").session(postLoginSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("alice@recipehub.test"));

        // Logout invalidates session
        mockMvc.perform(post("/api/auth/logout")
                        .session(postLoginSession)
                        .with(xsrf()))
                .andExpect(status().isOk());

        assertTrue(postLoginSession.isInvalid(), "Session must be invalidated after logout");

        // Reusing invalidated session cannot access protected endpoints
        mockMvc.perform(get("/api/saved-recipes").session(postLoginSession))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void login_rejectsInvalidCredentials() throws Exception {
        String wrongPass = """
                {"email":"alice@recipehub.test","password":"WrongPassword!"}
                """;

        mockMvc.perform(post("/api/auth/login")
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(wrongPass))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Invalid email or password"));
    }

    // -------------------------------------------------------------------------
    // Role-Based Access Control (RBAC) Tests
    // -------------------------------------------------------------------------

    @Test
    void authorization_enforcesRoleAndOwnershipBoundaries() throws Exception {
        // Anonymous user cannot access admin or protected endpoints
        mockMvc.perform(get("/api/admin/recipes/pending")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/admin/stats")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/recipes/my")).andExpect(status().isUnauthorized());
        mockMvc.perform(get("/api/saved-recipes")).andExpect(status().isUnauthorized());

        // Anonymous user cannot view a PENDING recipe by ID
        mockMvc.perform(get("/api/recipes/" + pendingRecipe.getId())).andExpect(status().isForbidden());

        // EXPLORER cannot access admin endpoints or create recipes
        mockMvc.perform(get("/api/admin/recipes/pending")
                        .with(user(new com.recipehub.config.RecipeHubUserDetails(explorer))))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/recipes")
                        .with(user(new com.recipehub.config.RecipeHubUserDetails(explorer)))
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Hack\",\"ingredients\":\"A\",\"instructions\":\"B\"}"))
                .andExpect(status().isForbidden());

        // CONTRIBUTOR cannot access admin endpoints
        mockMvc.perform(put("/api/admin/recipes/" + pendingRecipe.getId() + "/approve")
                        .with(user(new com.recipehub.config.RecipeHubUserDetails(contributor1)))
                        .with(xsrf()))
                .andExpect(status().isForbidden());

        // CONTRIBUTOR 2 cannot modify or delete CONTRIBUTOR 1's recipe
        String editPayload = """
                {"title":"Hijacked Recipe","description":"Desc","ingredients":"Ing","instructions":"Step 1","category":"Curry"}
                """;
        mockMvc.perform(put("/api/recipes/" + approvedRecipe.getId())
                        .with(user(new com.recipehub.config.RecipeHubUserDetails(contributor2)))
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(editPayload))
                .andExpect(status().isForbidden());

        mockMvc.perform(delete("/api/recipes/" + approvedRecipe.getId())
                        .with(user(new com.recipehub.config.RecipeHubUserDetails(contributor2)))
                        .with(xsrf()))
                .andExpect(status().isForbidden());
    }

    // -------------------------------------------------------------------------
    // End-to-End Recipe, Moderation, Review, and Saved Recipe Flows
    // -------------------------------------------------------------------------

    @Test
    void recipeLifecycle_createApproveSearchReviewAndSave() throws Exception {
        var chefPrincipal = user(new com.recipehub.config.RecipeHubUserDetails(contributor1));
        var adminPrincipal = user(new com.recipehub.config.RecipeHubUserDetails(admin));
        var explorerPrincipal = user(new com.recipehub.config.RecipeHubUserDetails(explorer));

        // 1. Contributor creates a new recipe (starts PENDING)
        String newRecipeJson = """
                {
                  "title": "Butter Chicken",
                  "description": "Velvety tomato curry",
                  "ingredients": "Chicken, Butter, Tomatoes, Cream",
                  "instructions": "Grill chicken and simmer in spiced tomato butter gravy.",
                  "category": "Curry"
                }
                """;

        MvcResult createResult = mockMvc.perform(post("/api/recipes")
                        .with(chefPrincipal)
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(newRecipeJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipe.status").value("PENDING"))
                .andReturn();

        JsonNode createdNode = objectMapper.readTree(createResult.getResponse().getContentAsString());
        long createdId = createdNode.path("recipe").path("id").asLong();

        // 2. Contributor updates own recipe
        String updateJson = """
                {
                  "title": "Classic Butter Chicken",
                  "description": "Velvety spiced tomato butter curry",
                  "ingredients": "Chicken, Butter, Tomatoes, Cream, Kasuri Methi",
                  "instructions": "Grill chicken and simmer in spiced gravy.",
                  "category": "Curry"
                }
                """;
        mockMvc.perform(put("/api/recipes/" + createdId)
                        .with(chefPrincipal)
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(updateJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.recipe.title").value("Classic Butter Chicken"));

        // 3. Admin views pending queue & stats, then approves recipe
        mockMvc.perform(get("/api/admin/stats").with(adminPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pendingRecipes").value(2));

        mockMvc.perform(put("/api/admin/recipes/" + createdId + "/approve")
                        .with(adminPrincipal)
                        .with(xsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));

        // 4. Public search finds the newly approved recipe by ingredient ("Kasuri Methi")
        mockMvc.perform(get("/api/recipes").param("search", "Kasuri Methi").param("category", "Curry"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Classic Butter Chicken"));

        // 5. Explorer submits a 5-star review; invalid rating fails with 400
        mockMvc.perform(post("/api/recipes/" + createdId + "/reviews")
                        .with(explorerPrincipal)
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": 6, \"comment\": \"Too high\"}"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(post("/api/recipes/" + createdId + "/reviews")
                        .with(explorerPrincipal)
                        .with(xsrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\": 5, \"comment\": \"Rich and flavorful!\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.review.rating").value(5));

        // Average rating updated on recipe
        mockMvc.perform(get("/api/recipes/" + createdId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.averageRating").value(5.0));

        // 6. Explorer saves and removes saved recipe
        mockMvc.perform(post("/api/recipes/" + createdId + "/save")
                        .with(explorerPrincipal)
                        .with(xsrf()))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/recipes/" + createdId + "/is-saved").with(explorerPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.isSaved").value(true));

        mockMvc.perform(get("/api/saved-recipes").with(explorerPrincipal))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(createdId));

        mockMvc.perform(delete("/api/recipes/" + createdId + "/save")
                        .with(explorerPrincipal)
                        .with(xsrf()))
                .andExpect(status().isOk());

        // 7. Admin rejects pendingRecipe and Contributor deletes created recipe
        mockMvc.perform(put("/api/admin/recipes/" + pendingRecipe.getId() + "/reject")
                        .with(adminPrincipal)
                        .with(xsrf()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        mockMvc.perform(delete("/api/recipes/" + createdId)
                        .with(chefPrincipal)
                        .with(xsrf()))
                .andExpect(status().isOk());
    }

    @Test
    void discoveryEndpointsAndStaticPageSecurity_workAsExpected() throws Exception {
        var explorerPrincipal = user(new com.recipehub.config.RecipeHubUserDetails(explorer));
        var adminPrincipal = user(new com.recipehub.config.RecipeHubUserDetails(admin));

        // Public CSRF endpoint and public pages return 200 and set XSRF-TOKEN cookie
        MvcResult csrfResult = mockMvc.perform(get("/api/auth/csrf"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(cookie().exists("XSRF-TOKEN"))
                .andReturn();

        Cookie xsrfCookie = csrfResult.getResponse().getCookie("XSRF-TOKEN");
        assertNotNull(xsrfCookie);

        // Verify the cookie token returned by GET /api/auth/csrf is accepted by POST /api/auth/login
        mockMvc.perform(post("/api/auth/login")
                        .cookie(xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\":\"alice@recipehub.test\",\"password\":\"AlicePass123!\"}"))
                .andExpect(status().isOk());

        mockMvc.perform(get("/index.html")).andExpect(status().isOk());

        // Public trending & category stats endpoints (JDBC PreparedStatement)
        mockMvc.perform(get("/api/recipes/trending").param("limit", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].title").value("Veg Biryani"));

        mockMvc.perform(get("/api/recipes/categories/stats"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].category").value("Rice"));

        // Admin HTML page is blocked for Explorer and allowed for Admin
        mockMvc.perform(get("/admin.html").with(explorerPrincipal))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/admin.html").with(adminPrincipal))
                .andExpect(status().isOk());
    }
}
