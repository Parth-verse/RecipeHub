package com.recipehub.dto;

/**
 * Response DTO for recipe category breakdown statistics.
 */
public class CategoryStatsResponse {
    private String category;
    private long recipeCount;
    private double averageRating;

    public CategoryStatsResponse() {
    }

    public CategoryStatsResponse(String category, long recipeCount, double averageRating) {
        this.category = category;
        this.recipeCount = recipeCount;
        this.averageRating = averageRating;
    }

    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public long getRecipeCount() { return recipeCount; }
    public void setRecipeCount(long recipeCount) { this.recipeCount = recipeCount; }
    public double getAverageRating() { return averageRating; }
    public void setAverageRating(double averageRating) { this.averageRating = averageRating; }
}
