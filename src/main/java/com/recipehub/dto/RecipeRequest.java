package com.recipehub.dto;

/**
 * Request DTO for creating or updating a recipe.
 * Status, userId, authorName, and averageRating are controlled exclusively on the server.
 */
public class RecipeRequest {
    private String title;
    private String description;
    private String ingredients;
    private String instructions;
    private String imageUrl;
    private String category;

    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getIngredients() { return ingredients; }
    public void setIngredients(String ingredients) { this.ingredients = ingredients; }
    public String getInstructions() { return instructions; }
    public void setInstructions(String instructions) { this.instructions = instructions; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
}
