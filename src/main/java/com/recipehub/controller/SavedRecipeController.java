package com.recipehub.controller;

import com.recipehub.config.SecurityUtils;
import com.recipehub.model.Recipe;
import com.recipehub.model.SavedRecipe;
import com.recipehub.model.User;
import com.recipehub.service.SavedRecipeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * SavedRecipeController provides endpoints for bookmarking, unbookmarking,
 * and listing saved recipes using Spring Security's authenticated principal.
 */
@RestController
@RequestMapping("/api")
public class SavedRecipeController {

    private final SavedRecipeService savedRecipeService;

    public SavedRecipeController(SavedRecipeService savedRecipeService) {
        this.savedRecipeService = savedRecipeService;
    }

    /**
     * GET /api/saved-recipes
     * Protected: Returns all recipes bookmarked by the currently authenticated user.
     */
    @GetMapping("/saved-recipes")
    @PreAuthorize("hasAnyRole('EXPLORER','CONTRIBUTOR','ADMIN')")
    public ResponseEntity<?> getMySavedRecipes() {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Please log in to view saved recipes"));
        }

        List<Recipe> savedRecipes = savedRecipeService.getSavedRecipesForUser(currentUser.getId());
        return ResponseEntity.ok(savedRecipes);
    }

    /**
     * POST /api/recipes/{id}/save
     * Protected: Saves/bookmarks an approved recipe for the authenticated user.
     */
    @PostMapping("/recipes/{id}/save")
    @PreAuthorize("hasAnyRole('EXPLORER','CONTRIBUTOR','ADMIN')")
    public ResponseEntity<?> saveRecipe(@PathVariable Long id) {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Please log in to save recipes"));
        }

        SavedRecipe bookmark = savedRecipeService.saveRecipe(id, currentUser);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Recipe saved successfully");
        response.put("savedRecipeId", bookmark.getId());
        response.put("recipeId", id);
        return ResponseEntity.ok(response);
    }

    /**
     * DELETE /api/recipes/{id}/save
     * Protected: Removes a recipe from the authenticated user's saved list.
     */
    @DeleteMapping("/recipes/{id}/save")
    @PreAuthorize("hasAnyRole('EXPLORER','CONTRIBUTOR','ADMIN')")
    public ResponseEntity<?> removeSavedRecipe(@PathVariable Long id) {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Please log in to remove saved recipes"));
        }

        savedRecipeService.removeSavedRecipe(id, currentUser);
        return ResponseEntity.ok(Map.of("message", "Recipe removed from saved collection", "recipeId", id));
    }

    /**
     * GET /api/recipes/{id}/is-saved
     * Public: Returns false for anonymous users, or the user's saved status if logged in.
     */
    @GetMapping("/recipes/{id}/is-saved")
    public ResponseEntity<Map<String, Boolean>> isRecipeSaved(@PathVariable Long id) {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) {
            return ResponseEntity.ok(Map.of("isSaved", false));
        }

        boolean saved = savedRecipeService.isRecipeSaved(id, currentUser.getId());
        return ResponseEntity.ok(Map.of("isSaved", saved));
    }
}
