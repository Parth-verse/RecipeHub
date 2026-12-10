package com.recipehub.dto;

/**
 * Request DTO for submitting a recipe rating and review comment.
 */
public class ReviewRequest {
    private Integer rating;
    private String comment;

    public Integer getRating() { return rating; }
    public void setRating(Integer rating) { this.rating = rating; }
    public String getComment() { return comment; }
    public void setComment(String comment) { this.comment = comment; }
}
