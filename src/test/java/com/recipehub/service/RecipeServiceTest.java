package com.recipehub.service;

import com.recipehub.dao.RecipeAnalyticsDao;
import com.recipehub.dto.RecipeRequest;
import com.recipehub.exception.ResourceNotFoundException;
import com.recipehub.exception.UnauthorizedActionException;
import com.recipehub.model.Recipe;
import com.recipehub.model.User;
import com.recipehub.repository.RecipeRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class RecipeServiceTest {

    @Mock
    private RecipeRepository recipeRepository;

    @Mock
    private RecipeAnalyticsDao jdbcDao;

    private RecipeService recipeService;
    private User contributor;
    private User otherContributor;
    private User admin;

    @BeforeEach
    void setUp() {
        recipeService = new RecipeService(recipeRepository, jdbcDao);
        contributor = new User("Chef One", "chef1@example.com", "hash", "CONTRIBUTOR");
        contributor.setId(10L);

        otherContributor = new User("Chef Two", "chef2@example.com", "hash", "CONTRIBUTOR");
        otherContributor.setId(20L);

        admin = new User("Admin", "admin@example.com", "hash", "ADMIN");
        admin.setId(1L);
    }

    @Test
    void createRecipe_setsPendingStatusAndAuthorMetadata() {
        RecipeRequest req = buildRequest("Garlic Pasta");
        when(recipeRepository.save(any(Recipe.class))).thenAnswer(inv -> inv.getArgument(0));

        Recipe created = recipeService.createRecipe(req, contributor);

        assertEquals("PENDING", created.getStatus());
        assertEquals(10L, created.getUserId());
        assertEquals("Chef One", created.getAuthorName());
        assertEquals(0.0, created.getAverageRating());
    }

    @Test
    void updateRecipe_byOwnerResetsStatusToPending() {
        Recipe existing = buildExistingRecipe(100L, 10L, "APPROVED");
        when(recipeRepository.findById(100L)).thenReturn(Optional.of(existing));
        when(recipeRepository.save(any(Recipe.class))).thenAnswer(inv -> inv.getArgument(0));

        Recipe updated = recipeService.updateRecipe(100L, buildRequest("Updated Pasta"), contributor);

        assertEquals("Updated Pasta", updated.getTitle());
        assertEquals("PENDING", updated.getStatus());
    }

    @Test
    void updateRecipe_byAnotherContributorThrowsUnauthorized() {
        Recipe existing = buildExistingRecipe(100L, 10L, "APPROVED");
        when(recipeRepository.findById(100L)).thenReturn(Optional.of(existing));

        assertThrows(UnauthorizedActionException.class, () ->
                recipeService.updateRecipe(100L, buildRequest("Hijacked"), otherContributor));

        verify(recipeRepository, never()).save(any());
    }

    @Test
    void deleteRecipe_byNonOwnerThrowsUnauthorized() {
        Recipe existing = buildExistingRecipe(100L, 10L, "APPROVED");
        when(recipeRepository.findById(100L)).thenReturn(Optional.of(existing));

        assertThrows(UnauthorizedActionException.class, () ->
                recipeService.deleteRecipe(100L, otherContributor));

        verify(recipeRepository, never()).delete(any());
    }

    @Test
    void deleteRecipe_byAdminSucceeds() {
        Recipe existing = buildExistingRecipe(100L, 10L, "APPROVED");
        when(recipeRepository.findById(100L)).thenReturn(Optional.of(existing));

        assertTrue(recipeService.deleteRecipe(100L, admin));
        verify(recipeRepository).delete(existing);
    }

    @Test
    void approveAndRejectRecipe_updateStatusCorrectly() {
        Recipe pending = buildExistingRecipe(100L, 10L, "PENDING");
        when(recipeRepository.findById(100L)).thenReturn(Optional.of(pending));
        when(recipeRepository.save(any(Recipe.class))).thenAnswer(inv -> inv.getArgument(0));

        Recipe approved = recipeService.approveRecipe(100L);
        assertEquals("APPROVED", approved.getStatus());

        assertThrows(IllegalArgumentException.class, () -> recipeService.approveRecipe(100L));

        Recipe rejected = recipeService.rejectRecipe(100L);
        assertEquals("REJECTED", rejected.getStatus());
    }

    @Test
    void getRecipeByIdForViewer_hidesPendingFromPublic() {
        Recipe pending = buildExistingRecipe(100L, 10L, "PENDING");
        when(recipeRepository.findById(100L)).thenReturn(Optional.of(pending));

        assertThrows(UnauthorizedActionException.class, () ->
                recipeService.getRecipeByIdForViewer(100L, otherContributor));
        assertSame(pending, recipeService.getRecipeByIdForViewer(100L, contributor));
        assertSame(pending, recipeService.getRecipeByIdForViewer(100L, admin));
    }

    @Test
    void approveRecipe_missingThrowsNotFound() {
        when(recipeRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(ResourceNotFoundException.class, () -> recipeService.approveRecipe(999L));
    }

    private RecipeRequest buildRequest(String title) {
        RecipeRequest req = new RecipeRequest();
        req.setTitle(title);
        req.setDescription("Simple description");
        req.setIngredients("Pasta, Garlic, Olive Oil");
        req.setInstructions("Boil pasta and toss with garlic oil.");
        req.setCategory("Italian");
        return req;
    }

    private Recipe buildExistingRecipe(Long id, Long ownerId, String status) {
        Recipe r = new Recipe("Original", "Desc", "Ing", "Inst", null, "Italian", status, ownerId, "Chef One");
        r.setId(id);
        return r;
    }
}
