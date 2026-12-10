package com.recipehub.service;

import com.recipehub.dto.ReviewRequest;
import com.recipehub.exception.ConflictException;
import com.recipehub.exception.UnauthorizedActionException;
import com.recipehub.model.Recipe;
import com.recipehub.model.Review;
import com.recipehub.model.User;
import com.recipehub.repository.RecipeRepository;
import com.recipehub.repository.ReviewRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class ReviewServiceTest {

    @Mock
    private ReviewRepository reviewRepository;

    @Mock
    private RecipeRepository recipeRepository;

    private ReviewService reviewService;
    private User explorer;
    private User otherUser;
    private Recipe approvedRecipe;

    @BeforeEach
    void setUp() {
        reviewService = new ReviewService(reviewRepository, recipeRepository);
        explorer = new User("Alice", "alice@example.com", "hash", "EXPLORER");
        explorer.setId(5L);

        otherUser = new User("Bob", "bob@example.com", "hash", "EXPLORER");
        otherUser.setId(6L);

        approvedRecipe = new Recipe("Biryani", "Desc", "Rice", "Cook", null, "Rice", "APPROVED", 10L, "Chef");
        approvedRecipe.setId(50L);
    }

    @Test
    void addReview_savesAndRecalculatesAverageRating() {
        ReviewRequest req = new ReviewRequest();
        req.setRating(4);
        req.setComment("Great flavor!");

        Review existing = new Review(5, "Awesome", 6L, 50L, "Bob");
        Review saved = new Review(4, "Great flavor!", 5L, 50L, "Alice");

        when(recipeRepository.findById(50L)).thenReturn(Optional.of(approvedRecipe));
        when(reviewRepository.existsByUserIdAndRecipeId(5L, 50L)).thenReturn(false);
        when(reviewRepository.save(any(Review.class))).thenReturn(saved);
        when(reviewRepository.findByRecipeId(50L)).thenReturn(List.of(existing, saved));

        Review result = reviewService.addReview(50L, req, explorer);

        assertEquals(4, result.getRating());
        assertEquals(4.5, approvedRecipe.getAverageRating());
        verify(recipeRepository).save(approvedRecipe);
    }

    @Test
    void addReview_rejectsInvalidRatingRange() {
        ReviewRequest req = new ReviewRequest();
        req.setRating(6);

        when(recipeRepository.findById(50L)).thenReturn(Optional.of(approvedRecipe));

        assertThrows(IllegalArgumentException.class, () -> reviewService.addReview(50L, req, explorer));
        verify(reviewRepository, never()).save(any());
    }

    @Test
    void addReview_rejectsDuplicateReviewBySameUser() {
        ReviewRequest req = new ReviewRequest();
        req.setRating(5);

        when(recipeRepository.findById(50L)).thenReturn(Optional.of(approvedRecipe));
        when(reviewRepository.existsByUserIdAndRecipeId(5L, 50L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> reviewService.addReview(50L, req, explorer));
    }

    @Test
    void addReview_rejectsPendingRecipe() {
        approvedRecipe.setStatus("PENDING");
        ReviewRequest req = new ReviewRequest();
        req.setRating(5);

        when(recipeRepository.findById(50L)).thenReturn(Optional.of(approvedRecipe));

        assertThrows(IllegalArgumentException.class, () -> reviewService.addReview(50L, req, explorer));
    }

    @Test
    void deleteReview_blocksNonAuthor() {
        Review review = new Review(4, "Nice", 5L, 50L, "Alice");
        review.setId(77L);

        when(reviewRepository.findById(77L)).thenReturn(Optional.of(review));

        assertThrows(UnauthorizedActionException.class, () -> reviewService.deleteReview(77L, otherUser));
        verify(reviewRepository, never()).delete(any());
    }
}
