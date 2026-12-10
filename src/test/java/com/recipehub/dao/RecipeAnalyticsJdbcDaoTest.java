package com.recipehub.dao;

import com.recipehub.dto.AdminStatsResponse;
import com.recipehub.dto.CategoryStatsResponse;
import com.recipehub.dto.TrendingRecipeResponse;
import com.recipehub.model.Recipe;
import com.recipehub.model.Review;
import com.recipehub.model.SavedRecipe;
import com.recipehub.model.User;
import com.recipehub.repository.RecipeRepository;
import com.recipehub.repository.ReviewRepository;
import com.recipehub.repository.SavedRecipeRepository;
import com.recipehub.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class RecipeAnalyticsJdbcDaoTest {

    @Autowired
    private RecipeAnalyticsJdbcDao jdbcDao;

    @Autowired
    private RecipeRepository recipeRepository;

    @Autowired
    private ReviewRepository reviewRepository;

    @Autowired
    private SavedRecipeRepository savedRecipeRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private Long chefId;
    private Long explorerId;

    @BeforeEach
    void setUpDatabase() {
        savedRecipeRepository.deleteAll();
        reviewRepository.deleteAll();
        recipeRepository.deleteAll();
        userRepository.deleteAll();

        User admin = userRepository.save(new User("Admin", "admin@test.com", passwordEncoder.encode("AdminPass1!"), "ADMIN"));
        User chef = userRepository.save(new User("Chef", "chef@test.com", passwordEncoder.encode("ChefPass1!"), "CONTRIBUTOR"));
        User explorer = userRepository.save(new User("Explorer", "explorer@test.com", passwordEncoder.encode("ExplorerPass1!"), "EXPLORER"));
        assertNotNull(admin.getId());
        chefId = chef.getId();
        explorerId = explorer.getId();

        Recipe paneer = new Recipe("Paneer Butter Masala", "Creamy tomato curry", "Paneer, Butter, Tomatoes",
                "Cook tomatoes and simmer paneer.", null, "Curry", "APPROVED", chefId, "Chef");
        paneer.setAverageRating(4.8);
        paneer = recipeRepository.save(paneer);

        Recipe dosa = new Recipe("Masala Dosa", "Crispy rice crepe", "Rice batter, Potatoes, Mustard seeds",
                "Spread batter and fill potatoes.", null, "Breakfast", "APPROVED", chefId, "Chef");
        dosa.setAverageRating(4.2);
        dosa = recipeRepository.save(dosa);

        Recipe secretPending = new Recipe("Hidden Draft", "Not approved", "Secret spice",
                "Pending steps", null, "Curry", "PENDING", chefId, "Chef");
        recipeRepository.save(secretPending);

        // Add reviews & bookmarks to boost Paneer Butter Masala popularity
        reviewRepository.save(new Review(5, "Delicious!", explorerId, paneer.getId(), "Explorer"));
        reviewRepository.save(new Review(5, "Loved it!", chefId, paneer.getId(), "Chef"));
        savedRecipeRepository.save(new SavedRecipe(explorerId, paneer.getId()));
        savedRecipeRepository.save(new SavedRecipe(explorerId, dosa.getId()));
    }

    @Test
    void searchApprovedRecipes_combinesKeywordCategoryAndMinRating() {
        // Keyword matches ingredients ("tomatoes") AND category "Curry" AND minRating 4.5
        List<Recipe> results = jdbcDao.searchApprovedRecipes("tomatoes", "Curry", 4.5, "rating");

        assertEquals(1, results.size());
        assertEquals("Paneer Butter Masala", results.get(0).getTitle());

        // Sorting by title A-Z returns Masala Dosa before Paneer Butter Masala
        List<Recipe> sortedByTitle = jdbcDao.searchApprovedRecipes(null, "All", null, "title");
        assertEquals(2, sortedByTitle.size());
        assertEquals("Masala Dosa", sortedByTitle.get(0).getTitle());
        assertEquals("Paneer Butter Masala", sortedByTitle.get(1).getTitle());
    }

    @Test
    void searchApprovedRecipes_preventsSqlInjection() {
        List<Recipe> injected = jdbcDao.searchApprovedRecipes("' OR '1'='1", null, null, "rating");
        assertTrue(injected.isEmpty());

        List<Recipe> dropAttempt = jdbcDao.searchApprovedRecipes("'; DROP TABLE recipes; --", "Curry", null, "invalid_sort");
        assertTrue(dropAttempt.isEmpty());

        // Confirm table and rows remain intact
        assertEquals(3, recipeRepository.count());
    }

    @Test
    void findTrendingRecipes_ranksByPopularityWithCounts() {
        List<TrendingRecipeResponse> trending = jdbcDao.findTrendingRecipes(5);

        assertEquals(2, trending.size());
        TrendingRecipeResponse top = trending.get(0);
        assertEquals("Paneer Butter Masala", top.getTitle());
        assertEquals(2, top.getReviewCount());
        assertEquals(1, top.getSavedCount());
        assertTrue(top.getPopularityScore() > trending.get(1).getPopularityScore());
    }

    @Test
    void getCategoryAndPlatformStatistics_returnAccurateAggregations() {
        List<CategoryStatsResponse> categories = jdbcDao.getCategoryStatistics();
        assertEquals(2, categories.size());

        AdminStatsResponse stats = jdbcDao.getPlatformStatistics();
        assertEquals(3, stats.getTotalUsers());
        assertEquals(1, stats.getAdminCount());
        assertEquals(1, stats.getContributorCount());
        assertEquals(1, stats.getExplorerCount());
        assertEquals(3, stats.getTotalRecipes());
        assertEquals(2, stats.getApprovedRecipes());
        assertEquals(1, stats.getPendingRecipes());
        assertEquals(0, stats.getRejectedRecipes());
        assertEquals(2, stats.getTotalReviews());
        assertEquals(2, stats.getTotalSavedRecipes());
        assertEquals(4.5, stats.getAveragePlatformRating());
    }
}
