package com.recipehub.dto;

/**
 * Response DTO containing platform-wide statistics for the Admin dashboard.
 */
public class AdminStatsResponse {
    private long totalUsers;
    private long adminCount;
    private long contributorCount;
    private long explorerCount;
    private long totalRecipes;
    private long approvedRecipes;
    private long pendingRecipes;
    private long rejectedRecipes;
    private long totalReviews;
    private long totalSavedRecipes;
    private double averagePlatformRating;

    public long getTotalUsers() { return totalUsers; }
    public void setTotalUsers(long totalUsers) { this.totalUsers = totalUsers; }
    public long getAdminCount() { return adminCount; }
    public void setAdminCount(long adminCount) { this.adminCount = adminCount; }
    public long getContributorCount() { return contributorCount; }
    public void setContributorCount(long contributorCount) { this.contributorCount = contributorCount; }
    public long getExplorerCount() { return explorerCount; }
    public void setExplorerCount(long explorerCount) { this.explorerCount = explorerCount; }
    public long getTotalRecipes() { return totalRecipes; }
    public void setTotalRecipes(long totalRecipes) { this.totalRecipes = totalRecipes; }
    public long getApprovedRecipes() { return approvedRecipes; }
    public void setApprovedRecipes(long approvedRecipes) { this.approvedRecipes = approvedRecipes; }
    public long getPendingRecipes() { return pendingRecipes; }
    public void setPendingRecipes(long pendingRecipes) { this.pendingRecipes = pendingRecipes; }
    public long getRejectedRecipes() { return rejectedRecipes; }
    public void setRejectedRecipes(long rejectedRecipes) { this.rejectedRecipes = rejectedRecipes; }
    public long getTotalReviews() { return totalReviews; }
    public void setTotalReviews(long totalReviews) { this.totalReviews = totalReviews; }
    public long getTotalSavedRecipes() { return totalSavedRecipes; }
    public void setTotalSavedRecipes(long totalSavedRecipes) { this.totalSavedRecipes = totalSavedRecipes; }
    public double getAveragePlatformRating() { return averagePlatformRating; }
    public void setAveragePlatformRating(double averagePlatformRating) { this.averagePlatformRating = averagePlatformRating; }
}
