package com.recipehub.controller;

import com.recipehub.config.SecurityUtils;
import com.recipehub.dto.ReviewRequest;
import com.recipehub.model.Review;
import com.recipehub.model.User;
import com.recipehub.service.ReviewService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * ReviewController exposes endpoints for reading, submitting, and deleting recipe reviews.
 * Uses Spring Security's SecurityContext (via SecurityUtils) instead of raw HttpSession attributes.
 */
@RestController
@RequestMapping("/api")
public class ReviewController {

    private final ReviewService reviewService;

    public ReviewController(ReviewService reviewService) {
        this.reviewService = reviewService;
    }

    /**
     * GET /api/recipes/{recipeId}/reviews
     * Public: Returns all reviews for the specified recipe.
     */
    @GetMapping("/recipes/{recipeId}/reviews")
    public ResponseEntity<List<Review>> getReviewsByRecipeId(@PathVariable Long recipeId) {
        return ResponseEntity.ok(reviewService.getReviewsByRecipeId(recipeId));
    }

    /**
     * POST /api/recipes/{recipeId}/reviews
     * Protected: Allows authenticated users to submit a rating (1-5) and comment.
     */
    @PostMapping("/recipes/{recipeId}/reviews")
    @PreAuthorize("hasAnyRole('EXPLORER','CONTRIBUTOR','ADMIN')")
    public ResponseEntity<?> addReview(@PathVariable Long recipeId, @RequestBody ReviewRequest request) {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Please log in to submit a review"));
        }

        Review savedReview = reviewService.addReview(recipeId, request, currentUser);
        Map<String, Object> response = new HashMap<>();
        response.put("message", "Review submitted successfully");
        response.put("review", savedReview);
        return ResponseEntity.ok(response);
    }

    /**
     * DELETE /api/reviews/{id}
     * Protected: Deletes a review (allowed for review author or Admin).
     */
    @DeleteMapping("/reviews/{id}")
    @PreAuthorize("hasAnyRole('EXPLORER','CONTRIBUTOR','ADMIN')")
    public ResponseEntity<?> deleteReview(@PathVariable Long id) {
        User currentUser = SecurityUtils.getCurrentUser();
        if (currentUser == null) {
            return ResponseEntity.status(401).body(Map.of("message", "Please log in to delete a review"));
        }

        reviewService.deleteReview(id, currentUser);
        return ResponseEntity.ok(Map.of("message", "Review deleted successfully"));
    }
}
