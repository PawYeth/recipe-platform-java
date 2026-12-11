package com.recipeplatform.model;

/**
 * A comment on a recipe. Maps to one row of the "comments" table,
 * plus the author's name joined from the "users" table.
 */
public class Comment {
    private int id;
    private int recipeId;
    private int userId;
    private String authorName;
    private String content;
    private String createdAt;

    /** Returns the comment id. */
    public int getId() { return id; }
    /** Sets the comment id. */
    public void setId(int id) { this.id = id; }

    /** Returns the commented recipe id. */
    public int getRecipeId() { return recipeId; }
    /** Sets the commented recipe id. */
    public void setRecipeId(int recipeId) { this.recipeId = recipeId; }

    /** Returns the author's user id. */
    public int getUserId() { return userId; }
    /** Sets the author's user id. */
    public void setUserId(int userId) { this.userId = userId; }

    /** Returns the author's display name. */
    public String getAuthorName() { return authorName; }
    /** Sets the author's display name. */
    public void setAuthorName(String authorName) { this.authorName = authorName; }

    /** Returns the comment body text. */
    public String getContent() { return content; }
    /** Sets the comment body text. */
    public void setContent(String content) { this.content = content; }

    /** Returns the comment creation timestamp. */
    public String getCreatedAt() { return createdAt; }
    /** Sets the comment creation timestamp. */
    public void setCreatedAt(String createdAt) { this.createdAt = createdAt; }
}
