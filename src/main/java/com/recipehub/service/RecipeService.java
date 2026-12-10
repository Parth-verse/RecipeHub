package com.recipehub.service;

import com.recipehub.dao.RecipeAnalyticsDao;
import com.recipehub.dto.AdminStatsResponse;
import com.recipehub.dto.CategoryStatsResponse;
import com.recipehub.dto.RecipeRequest;
import com.recipehub.dto.TrendingRecipeResponse;
import com.recipehub.exception.ResourceNotFoundException;
import com.recipehub.exception.UnauthorizedActionException;
import com.recipehub.model.Recipe;
import com.recipehub.model.User;
import com.recipehub.repository.RecipeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * RecipeService coordinates recipe lifecycle, ownership checks, moderation,
 * and JDBC-backed search and analytics.
 */
@Service
public class RecipeService {

    private final RecipeRepository recipeRepository;
    private final RecipeAnalyticsDao recipeAnalyticsDao;

    public RecipeService(RecipeRepository recipeRepository,
                         RecipeAnalyticsDao recipeAnalyticsDao) {
        this.recipeRepository = recipeRepository;
        this.recipeAnalyticsDao = recipeAnalyticsDao;
    }

    public List<Recipe> getApprovedRecipes(String search, String category) {
        return getApprovedRecipes(search, category, null, null);
    }

    public List<Recipe> getApprovedRecipes(String search, String category, Double minRating, String sortBy) {
        return recipeAnalyticsDao.searchApprovedRecipes(search, category, minRating, sortBy);
    }

    public List<TrendingRecipeResponse> getTrendingRecipes(int limit) {
        return recipeAnalyticsDao.findTrendingRecipes(limit);
    }

    public List<CategoryStatsResponse> getCategoryStatistics() {
        return recipeAnalyticsDao.getCategoryStatistics();
    }

    public AdminStatsResponse getPlatformStatistics() {
        return recipeAnalyticsDao.getPlatformStatistics();
    }

    public Recipe getRecipeById(Long id) {
        return recipeRepository.findById(id).orElse(null);
    }

    /**
     * Returns a recipe if it is APPROVED, or if the viewer is the recipe owner or an ADMIN.
     */
    public Recipe getRecipeByIdForViewer(Long id, User viewer) {
        Recipe recipe = recipeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recipe not found with id: " + id));

        if ("APPROVED".equalsIgnoreCase(recipe.getStatus())) {
            return recipe;
        }

        boolean isOwner = viewer != null && recipe.getUserId() != null && recipe.getUserId().equals(viewer.getId());
        boolean isAdmin = viewer != null && "ADMIN".equalsIgnoreCase(viewer.getRole());
        if (!isOwner && !isAdmin) {
            throw new UnauthorizedActionException("You do not have permission to view this recipe");
        }
        return recipe;
    }

    @Transactional
    public Recipe createRecipe(RecipeRequest request, User user) {
        if (user == null) {
            throw new IllegalArgumentException("User must be logged in to create a recipe");
        }
        validateRecipeRequest(request);

        Recipe recipe = new Recipe();
        recipe.setTitle(request.getTitle().trim());
        recipe.setDescription(request.getDescription() != null ? request.getDescription().trim() : "");
        recipe.setIngredients(request.getIngredients().trim());
        recipe.setInstructions(request.getInstructions().trim());
        recipe.setImageUrl(normalizeImageUrl(request.getImageUrl()));
        recipe.setCategory(normalizeCategory(request.getCategory()));
        recipe.setUserId(user.getId());
        recipe.setAuthorName(user.getName());
        recipe.setStatus("PENDING");
        recipe.setAverageRating(0.0);

        return recipeRepository.save(recipe);
    }

    @Transactional
    public Recipe updateRecipe(Long id, RecipeRequest updated, User user) {
        if (user == null) {
            throw new IllegalArgumentException("User must be logged in to update a recipe");
        }
        Recipe existing = recipeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recipe not found with id: " + id));

        boolean isOwner = existing.getUserId() != null && existing.getUserId().equals(user.getId());
        boolean isAdmin = "ADMIN".equalsIgnoreCase(user.getRole());
        if (!isOwner && !isAdmin) {
            throw new UnauthorizedActionException("You are not authorized to edit this recipe");
        }

        validateRecipeRequest(updated);

        existing.setTitle(updated.getTitle().trim());
        existing.setDescription(updated.getDescription() != null ? updated.getDescription().trim() : "");
        existing.setIngredients(updated.getIngredients().trim());
        existing.setInstructions(updated.getInstructions().trim());
        existing.setImageUrl(normalizeImageUrl(updated.getImageUrl()));
        existing.setCategory(normalizeCategory(updated.getCategory()));

        if (!isAdmin) {
            existing.setStatus("PENDING");
        }

        return recipeRepository.save(existing);
    }

    @Transactional
    public boolean deleteRecipe(Long id, User user) {
        if (user == null) {
            throw new IllegalArgumentException("User must be logged in to delete a recipe");
        }
        Recipe existing = recipeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recipe not found with id: " + id));

        boolean isOwner = existing.getUserId() != null && existing.getUserId().equals(user.getId());
        boolean isAdmin = "ADMIN".equalsIgnoreCase(user.getRole());
        if (!isOwner && !isAdmin) {
            throw new UnauthorizedActionException("You are not authorized to delete this recipe");
        }

        recipeRepository.delete(existing);
        return true;
    }

    public List<Recipe> getRecipesByUserId(Long userId) {
        return recipeRepository.findByUserId(userId);
    }

    public List<Recipe> getPendingRecipes() {
        return recipeRepository.findByStatus("PENDING");
    }

    @Transactional
    public Recipe approveRecipe(Long id) {
        Recipe recipe = recipeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recipe not found with id: " + id));
        if ("APPROVED".equalsIgnoreCase(recipe.getStatus())) {
            throw new IllegalArgumentException("Recipe is already approved");
        }
        recipe.setStatus("APPROVED");
        return recipeRepository.save(recipe);
    }

    @Transactional
    public Recipe rejectRecipe(Long id) {
        Recipe recipe = recipeRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Recipe not found with id: " + id));
        if ("REJECTED".equalsIgnoreCase(recipe.getStatus())) {
            throw new IllegalArgumentException("Recipe is already rejected");
        }
        recipe.setStatus("REJECTED");
        return recipeRepository.save(recipe);
    }

    @Transactional
    public Recipe save(Recipe recipe) {
        return recipeRepository.save(recipe);
    }

    private void validateRecipeRequest(RecipeRequest request) {
        if (request == null) {
            throw new IllegalArgumentException("Recipe payload is required");
        }
        if (request.getTitle() == null || request.getTitle().trim().length() < 3) {
            throw new IllegalArgumentException("Recipe title must be at least 3 characters");
        }
        if (request.getIngredients() == null || request.getIngredients().trim().isEmpty()) {
            throw new IllegalArgumentException("Ingredients are required");
        }
        if (request.getInstructions() == null || request.getInstructions().trim().isEmpty()) {
            throw new IllegalArgumentException("Instructions are required");
        }
    }

    private String normalizeImageUrl(String imageUrl) {
        if (imageUrl == null || imageUrl.trim().isEmpty()) {
            return null;
        }
        String trimmed = imageUrl.trim();
        if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
            throw new IllegalArgumentException("Image URL must start with http:// or https://");
        }
        return trimmed;
    }

    private String normalizeCategory(String category) {
        if (category == null || category.trim().isEmpty()) {
            return "General";
        }
        return category.trim();
    }
}
