package com.recipehub.service;

import com.recipehub.dto.ReviewRequest;
import com.recipehub.exception.ConflictException;
import com.recipehub.exception.ResourceNotFoundException;
import com.recipehub.exception.UnauthorizedActionException;
import com.recipehub.model.Recipe;
import com.recipehub.model.Review;
import com.recipehub.model.User;
import com.recipehub.repository.RecipeRepository;
import com.recipehub.repository.ReviewRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * ReviewService manages business logic for recipe reviews, ratings,
 * duplicate prevention, and automatic average rating recalculation.
 */
@Service
public class ReviewService {

    private final ReviewRepository reviewRepository;
    private final RecipeRepository recipeRepository;

    public ReviewService(ReviewRepository reviewRepository, RecipeRepository recipeRepository) {
        this.reviewRepository = reviewRepository;
        this.recipeRepository = recipeRepository;
    }

    @Transactional
    public Review addReview(Long recipeId, ReviewRequest request, User user) {
        if (user == null) {
            throw new IllegalArgumentException("User must be logged in to submit a review");
        }
        Recipe recipe = recipeRepository.findById(recipeId)
                .orElseThrow(() -> new ResourceNotFoundException("Recipe not found with id: " + recipeId));

        if (!"APPROVED".equalsIgnoreCase(recipe.getStatus())) {
            throw new IllegalArgumentException("Only approved recipes can be reviewed");
        }
        if (request == null || request.getRating() == null || request.getRating() < 1 || request.getRating() > 5) {
            throw new IllegalArgumentException("Rating must be between 1 and 5");
        }
        if (reviewRepository.existsByUserIdAndRecipeId(user.getId(), recipeId)) {
            throw new ConflictException("You have already reviewed this recipe");
        }

        String comment = request.getComment() != null ? request.getComment().trim() : "";
        Review review = new Review(request.getRating(), comment, user.getId(), recipeId, user.getName());
        Review savedReview = reviewRepository.save(review);

        recalculateAverageRating(recipe);
        return savedReview;
    }

    public List<Review> getReviewsByRecipeId(Long recipeId) {
        return reviewRepository.findByRecipeId(recipeId);
    }

    @Transactional
    public boolean deleteReview(Long reviewId, User user) {
        if (user == null) {
            throw new IllegalArgumentException("User must be logged in to delete a review");
        }
        Review review = reviewRepository.findById(reviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Review not found with id: " + reviewId));

        boolean isAuthor = review.getUserId() != null && review.getUserId().equals(user.getId());
        boolean isAdmin = "ADMIN".equalsIgnoreCase(user.getRole());
        if (!isAuthor && !isAdmin) {
            throw new UnauthorizedActionException("You are not authorized to delete this review");
        }

        Long recipeId = review.getRecipeId();
        reviewRepository.delete(review);

        recipeRepository.findById(recipeId).ifPresent(this::recalculateAverageRating);
        return true;
    }

    private void recalculateAverageRating(Recipe recipe) {
        List<Review> reviews = reviewRepository.findByRecipeId(recipe.getId());
        if (reviews.isEmpty()) {
            recipe.setAverageRating(0.0);
        } else {
            double total = 0.0;
            for (Review r : reviews) {
                total += r.getRating();
            }
            double average = total / reviews.size();
            double roundedAverage = Math.round(average * 10.0) / 10.0;
            recipe.setAverageRating(roundedAverage);
        }
        recipeRepository.save(recipe);
    }
}
