package com.recipeplatform.dao;

import com.recipeplatform.model.Rating;
import java.sql.Connection;
import java.sql.SQLException;

/** Database operations for recipe star ratings. */
public interface RatingDao {

    /** Inserts or updates a user's star rating (1 to 5) for a recipe. */
    void upsert(int recipeId, int userId, int stars) throws SQLException;

    /**
     * Inserts or updates a user's star rating on an existing connection (for transactions).
     *
     * @param connection open transactional connection (not closed by this method)
     * @param recipeId   target recipe id
     * @param userId     rating user id
     * @param stars      star value between 1 and 5
     * @throws SQLException if a database error occurs
     */
    void upsert(Connection connection, int recipeId, int userId, int stars) throws SQLException;

    /** Returns the user's rating for a recipe, or null if they have not rated it yet. */
    Rating findByRecipeAndUser(int recipeId, int userId) throws SQLException;

    /** Returns the average star rating for a recipe, or 0.0 when there are no ratings. */
    double averageForRecipe(int recipeId) throws SQLException;

    /** Returns the total number of ratings for a recipe. */
    int countForRecipe(int recipeId) throws SQLException;
}
