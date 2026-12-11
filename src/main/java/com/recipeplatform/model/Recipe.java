package com.recipeplatform.model;

/**
 * A shared recipe. Maps to one row of the "recipes" table, plus two values
 * that are calculated when it is loaded: the author's name and the rating summary.
 */
public class Recipe {
    private int id;
    private String title;
    private String ingredients;   // one ingredient per line
    private String instructions;
    private String photoPath;     // optional uploaded image filename in uploads dir
    private String status;        // PENDING, APPROVED or REJECTED
    private int userId;           // id of the author
    private String authorName;    // joined from the users table
    private String createdAt;
    private double avgRating;     // average of all star ratings (0 when none)
    private int ratingCount;      // how many ratings the recipe has

    /** Returns the recipe id. */
    public int getId() { return id; }
    /** Sets the recipe id. */
    public void setId(int id) { this.id = id; }

    /** Returns the recipe title. */
    public String getTitle() { return title; }
    /** Sets the recipe title. */
    public void setTitle(String title) { this.title = title; }

    /** Returns the ingredients text (one per line). */
    public String getIngredients() { return ingredients; }
    /** Sets the ingredients text (one per line). */
    public void setIngredients(String ingredients) { this.ingredients = ingredients; }

    /** Returns the preparation instructions. */
    public String getInstructions() { return instructions; }
    /** Sets the preparation instructions. */
    public void setInstructions(String instructions) { this.instructions = instructions; }

    /** Returns the uploaded image filename, or {@code null} if none. */
    public String getPhotoPath() { return photoPath; }
    /** Sets the uploaded image filename. */
    public void setPhotoPath(String photoPath) { this.photoPath = photoPath; }

    /** Returns the moderation status ({@code PENDING}, {@code APPROVED}, or {@code REJECTED}). */
    public String getStatus() { return status; }
    /** Sets the moderation status. */
    public void setStatus(String status) { this.status = status; }

    /** Returns the author's user id. */
    public int getUserId() { return userId; }
    /** Sets the author's user id. */
    public void setUserId(int userId) { this.userId = userId; }

    /** Returns the author's display name. */
    public String getAuthorName() { return authorName; }
    /** Sets the author's display name. */
    public void setAuthorName(String authorName) { this.authorName = authorName; }

    /** Returns the creation timestamp. */
    public String getCreatedAt() { return createdAt; }
    /** Sets the creation timestamp. */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }

    /** Returns the average star rating (0 when unrated). */
    public double getAvgRating() { return avgRating; }
    /** Sets the average star rating. */
    public void setAvgRating(double avgRating) { this.avgRating = avgRating; }

    /** Returns the total number of star ratings. */
    public int getRatingCount() { return ratingCount; }
    /** Sets the total number of star ratings. */
    public void setRatingCount(int ratingCount) { this.ratingCount = ratingCount; }
}
