package com.recipehub.dao;

import com.recipehub.dto.AdminStatsResponse;
import com.recipehub.dto.CategoryStatsResponse;
import com.recipehub.dto.TrendingRecipeResponse;
import com.recipehub.model.Recipe;

import java.util.List;

/**
 * Contract for direct JDBC PreparedStatement-based search and analytics queries.
 */
public interface RecipeAnalyticsDao {

    List<Recipe> searchApprovedRecipes(String keyword, String category, Double minRating, String sortBy);

    List<TrendingRecipeResponse> findTrendingRecipes(int limit);

    List<CategoryStatsResponse> getCategoryStatistics();

    AdminStatsResponse getPlatformStatistics();
}
