package com.recipehub.controller;

import com.recipehub.config.SecurityUtils;
import com.recipehub.dto.CategoryStatsResponse;
import com.recipehub.dto.RecipeRequest;
import com.recipehub.dto.TrendingRecipeResponse;
import com.recipehub.model.Recipe;
import com.recipehub.model.User;
import com.recipehub.service.RecipeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * RecipeController exposes public recipe discovery/search endpoints and
 * role-protected recipe authoring endpoints.
 */
@RestController
@RequestMapping("/api/recipes")
public class RecipeController {

    private final RecipeService recipeService;

    public RecipeController(RecipeService recipeService) {
        this.recipeService = recipeService;
    }

    /**
     * GET /api/recipes
     * Public: Returns APPROVED recipes filtered by optional keyword, category, minimum rating, and sort order.
     */
    @GetMapping
    public ResponseEntity<List<Recipe>> getAllApprovedRecipes(
            @RequestParam(required = false) String search,
            @RequestParam(required = false) String category,
            @RequestParam(required = false) Double minRating,
            @RequestParam(required = false) String sort) {
        List<Recipe> recipes = recipeService.getApprovedRecipes(search, category, minRating, sort);
        return ResponseEntity.ok(recipes);
    }

    /**
     * GET /api/recipes/trending
     * Public: Returns top trending APPROVED recipes computed via JDBC popularity aggregation.
     */
    @GetMapping("/trending")
    public ResponseEntity<List<TrendingRecipeResponse>> getTrendingRecipes(
            @RequestParam(defaultValue = "6") int limit) {
        return ResponseEntity.ok(recipeService.getTrendingRecipes(limit));
    }

    /**
     * GET /api/recipes/categories/stats
     * Public: Returns recipe counts and average ratings per category via JDBC aggregation.
     */
    @GetMapping("/categories/stats")
    public ResponseEntity<List<CategoryStatsResponse>> getCategoryStats() {
        return ResponseEntity.ok(recipeService.getCategoryStatistics());
    }

    /**
     * GET /api/recipes/my
     * Protected: Returns all recipes submitted by the logged-in Contributor or Admin.
     */
    @GetMapping("/my")
    @PreAuthorize("hasAnyRole('CONTRIBUTOR','ADMIN')")
    public ResponseEntity<?> getMyRecipes() {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Authentication required"));
        }
        return ResponseEntity.ok(recipeService.getRecipesByUserId(currentUser.getId()));
    }

    /**
     * GET /api/recipes/{id}
     * Public for APPROVED recipes; restricted to owner or ADMIN for PENDING/REJECTED recipes.
     */
    @GetMapping("/{id}")
    public ResponseEntity<Recipe> getRecipeById(@PathVariable Long id) {
        User currentUser = SecurityUtils.getCurrentUser();
        Recipe recipe = recipeService.getRecipeByIdForViewer(id, currentUser);
        return ResponseEntity.ok(recipe);
    }

    /**
     * POST /api/recipes
     * Protected: Allows Contributors or Admins to create a new recipe (starts as PENDING).
     */
    @PostMapping
    @PreAuthorize("hasAnyRole('CONTRIBUTOR','ADMIN')")
    public ResponseEntity<?> createRecipe(@RequestBody RecipeRequest request) {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Authentication required"));
        }
        Recipe saved = recipeService.createRecipe(request, currentUser);
        return ResponseEntity.ok(Map.of(
                "message", "Recipe submitted successfully! It is currently PENDING admin approval.",
                "recipe", saved
        ));
    }

    /**
     * PUT /api/recipes/{id}
     * Protected: Updates an existing recipe (enforces owner or ADMIN check in service).
     */
    @PutMapping("/{id}")
    @PreAuthorize("hasAnyRole('CONTRIBUTOR','ADMIN')")
    public ResponseEntity<?> updateRecipe(@PathVariable Long id, @RequestBody RecipeRequest request) {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Authentication required"));
        }
        Recipe updated = recipeService.updateRecipe(id, request, currentUser);
        return ResponseEntity.ok(Map.of(
                "message", "Recipe updated successfully!",
                "recipe", updated
        ));
    }

    /**
     * DELETE /api/recipes/{id}
     * Protected: Deletes a recipe (enforces owner or ADMIN check in service).
     */
    @DeleteMapping("/{id}")
    @PreAuthorize("hasAnyRole('CONTRIBUTOR','ADMIN')")
    public ResponseEntity<?> deleteRecipe(@PathVariable Long id) {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Authentication required"));
        }
        recipeService.deleteRecipe(id, currentUser);
        return ResponseEntity.ok(Map.of("message", "Recipe deleted successfully"));
    }
}
