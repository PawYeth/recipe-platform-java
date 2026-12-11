package com.recipeplatform.model;

/** A star rating (1 to 5) given by a user to a recipe. Maps to one row of the "ratings" table. */
public class Rating {
    private int id;
    private int recipeId;
    private int userId;
    private int stars;
    private String createdAt;

    /** Returns the rating id. */
    public int getId() { return id; }
    /** Sets the rating id. */
    public void setId(int id) { this.id = id; }

    /** Returns the rated recipe id. */
    public int getRecipeId() { return recipeId; }
    /** Sets the rated recipe id. */
    public void setRecipeId(int recipeId) { this.recipeId = recipeId; }

    /** Returns the rating user id. */
    public int getUserId() { return userId; }
    /** Sets the rating user id. */
    public void setUserId(int userId) { this.userId = userId; }

    /** Returns the star value (1 to 5). */
    public int getStars() { return stars; }
    /** Sets the star value (1 to 5). */
    public void setStars(int stars) { this.stars = stars; }

    /** Returns the rating timestamp. */
    public String getCreatedAt() { return createdAt; }
    /** Sets the rating timestamp. */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
