package com.recipehub.service;

import com.recipehub.exception.ConflictException;
import com.recipehub.exception.ResourceNotFoundException;
import com.recipehub.model.Recipe;
import com.recipehub.model.SavedRecipe;
import com.recipehub.model.User;
import com.recipehub.repository.RecipeRepository;
import com.recipehub.repository.SavedRecipeRepository;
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
class SavedRecipeServiceTest {

    @Mock
    private SavedRecipeRepository savedRecipeRepository;

    @Mock
    private RecipeRepository recipeRepository;

    private SavedRecipeService savedRecipeService;
    private User explorer;
    private Recipe approvedRecipe;

    @BeforeEach
    void setUp() {
        savedRecipeService = new SavedRecipeService(savedRecipeRepository, recipeRepository);
        explorer = new User("Alice", "alice@example.com", "hash", "EXPLORER");
        explorer.setId(5L);

        approvedRecipe = new Recipe("Masala Dosa", "Desc", "Batter", "Cook", null, "Breakfast", "APPROVED", 10L, "Chef");
        approvedRecipe.setId(30L);
    }

    @Test
    void saveRecipe_savesBookmarkSuccessfully() {
        when(recipeRepository.findById(30L)).thenReturn(Optional.of(approvedRecipe));
        when(savedRecipeRepository.existsByUserIdAndRecipeId(5L, 30L)).thenReturn(false);
        when(savedRecipeRepository.save(any(SavedRecipe.class))).thenAnswer(inv -> inv.getArgument(0));

        SavedRecipe saved = savedRecipeService.saveRecipe(30L, explorer);
        assertEquals(5L, saved.getUserId());
        assertEquals(30L, saved.getRecipeId());
    }

    @Test
    void saveRecipe_throwsConflictWhenAlreadySaved() {
        when(recipeRepository.findById(30L)).thenReturn(Optional.of(approvedRecipe));
        when(savedRecipeRepository.existsByUserIdAndRecipeId(5L, 30L)).thenReturn(true);

        assertThrows(ConflictException.class, () -> savedRecipeService.saveRecipe(30L, explorer));
        verify(savedRecipeRepository, never()).save(any());
    }

    @Test
    void removeSavedRecipe_throwsNotFoundWhenMissing() {
        when(savedRecipeRepository.findByUserIdAndRecipeId(5L, 30L)).thenReturn(Optional.empty());

        assertThrows(ResourceNotFoundException.class, () -> savedRecipeService.removeSavedRecipe(30L, explorer));
    }
}
