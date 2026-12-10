package com.recipehub.service;

import com.recipehub.exception.ConflictException;
import com.recipehub.exception.ResourceNotFoundException;
import com.recipehub.model.Recipe;
import com.recipehub.model.SavedRecipe;
import com.recipehub.model.User;
import com.recipehub.repository.RecipeRepository;
import com.recipehub.repository.SavedRecipeRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

/**
 * SavedRecipeService handles bookmarking, removing, and listing saved recipes for users.
 */
@Service
public class SavedRecipeService {

    private final SavedRecipeRepository savedRecipeRepository;
    private final RecipeRepository recipeRepository;

    public SavedRecipeService(SavedRecipeRepository savedRecipeRepository, RecipeRepository recipeRepository) {
        this.savedRecipeRepository = savedRecipeRepository;
        this.recipeRepository = recipeRepository;
    }

    @Transactional
    public SavedRecipe saveRecipe(Long recipeId, User user) {
        if (user == null) {
            throw new IllegalArgumentException("User must be logged in to save recipes");
        }
        Recipe recipe = recipeRepository.findById(recipeId)
                .orElseThrow(() -> new ResourceNotFoundException("Recipe not found with id: " + recipeId));

        if (!"APPROVED".equalsIgnoreCase(recipe.getStatus())) {
            throw new IllegalArgumentException("Only approved recipes can be saved");
        }
        if (savedRecipeRepository.existsByUserIdAndRecipeId(user.getId(), recipeId)) {
            throw new ConflictException("Recipe is already saved in your collection");
        }

        return savedRecipeRepository.save(new SavedRecipe(user.getId(), recipeId));
    }

    @Transactional
    public boolean removeSavedRecipe(Long recipeId, User user) {
        if (user == null) {
            throw new IllegalArgumentException("User must be logged in to remove saved recipes");
        }
        SavedRecipe bookmark = savedRecipeRepository.findByUserIdAndRecipeId(user.getId(), recipeId)
                .orElseThrow(() -> new ResourceNotFoundException("Recipe is not in your saved collection"));

        savedRecipeRepository.delete(bookmark);
        return true;
    }

    public List<Recipe> getSavedRecipesForUser(Long userId) {
        List<SavedRecipe> bookmarks = savedRecipeRepository.findByUserId(userId);
        List<Recipe> recipes = new ArrayList<>();

        for (SavedRecipe sr : bookmarks) {
            recipeRepository.findById(sr.getRecipeId()).ifPresent(recipes::add);
        }
        return recipes;
    }

    public boolean isRecipeSaved(Long recipeId, Long userId) {
        return savedRecipeRepository.existsByUserIdAndRecipeId(userId, recipeId);
    }
}
