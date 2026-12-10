package com.recipehub.controller;

import com.recipehub.dto.AdminStatsResponse;
import com.recipehub.model.Recipe;
import com.recipehub.service.RecipeService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * AdminController handles recipe moderation and platform analytics for Administrators.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
public class AdminController {

    private final RecipeService recipeService;

    public AdminController(RecipeService recipeService) {
        this.recipeService = recipeService;
    }

    /**
     * GET /api/admin/stats
     * Returns platform-wide counts and average rating computed via JDBC PreparedStatements.
     */
    @GetMapping("/stats")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<AdminStatsResponse> getPlatformStats() {
        return ResponseEntity.ok(recipeService.getPlatformStatistics());
    }

    /**
     * GET /api/admin/recipes/pending
     * Returns all recipes currently awaiting admin moderation.
     */
    @GetMapping("/recipes/pending")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<List<Recipe>> getPendingRecipes() {
        return ResponseEntity.ok(recipeService.getPendingRecipes());
    }

    /**
     * PUT /api/admin/recipes/{id}/approve
     * Approves a recipe so it becomes publicly visible.
     */
    @PutMapping("/recipes/{id}/approve")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> approveRecipe(@PathVariable Long id) {
        Recipe approved = recipeService.approveRecipe(id);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Recipe approved successfully");
        response.put("id", approved.getId());
        response.put("status", approved.getStatus());
        return ResponseEntity.ok(response);
    }

    /**
     * PUT /api/admin/recipes/{id}/reject
     * Rejects a recipe so it stays hidden from public listings.
     */
    @PutMapping("/recipes/{id}/reject")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<Map<String, Object>> rejectRecipe(@PathVariable Long id) {
        Recipe rejected = recipeService.rejectRecipe(id);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Recipe rejected successfully");
        response.put("id", rejected.getId());
        response.put("status", rejected.getStatus());
        return ResponseEntity.ok(response);
    }
}
