package com.recipehub.dto;

/**
 * Response DTO for trending/popular recipes ranked via JDBC aggregation.
 */
public class TrendingRecipeResponse {
    private Long id;
    private String title;
    private String description;
    private String imageUrl;
    private String category;
    private String authorName;
    private Double averageRating;
    private long reviewCount;
    private long savedCount;
    private double popularityScore;

    public TrendingRecipeResponse() {
    }

    public TrendingRecipeResponse(Long id, String title, String description, String imageUrl,
                                  String category, String authorName, Double averageRating,
                                  long reviewCount, long savedCount, double popularityScore) {
        this.id = id;
        this.title = title;
        this.description = description;
        this.imageUrl = imageUrl;
        this.category = category;
        this.authorName = authorName;
        this.averageRating = averageRating;
        this.reviewCount = reviewCount;
        this.savedCount = savedCount;
        this.popularityScore = popularityScore;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getImageUrl() { return imageUrl; }
    public void setImageUrl(String imageUrl) { this.imageUrl = imageUrl; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getAuthorName() { return authorName; }
    public void setAuthorName(String authorName) { this.authorName = authorName; }
    public Double getAverageRating() { return averageRating; }
    public void setAverageRating(Double averageRating) { this.averageRating = averageRating; }
    public long getReviewCount() { return reviewCount; }
    public void setReviewCount(long reviewCount) { this.reviewCount = reviewCount; }
    public long getSavedCount() { return savedCount; }
    public void setSavedCount(long savedCount) { this.savedCount = savedCount; }
    public double getPopularityScore() { return popularityScore; }
    public void setPopularityScore(double popularityScore) { this.popularityScore = popularityScore; }
}
