package com.recipeplatform.dao;

import com.recipeplatform.model.Recipe;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;

/** Database operations for recipes. */
public interface RecipeDao {

    /** Approved recipes, newest first. A blank search returns all of them. */
    List<Recipe> findApproved(String search) throws SQLException;

    /** Every recipe written by one user, whatever its status. */
    List<Recipe> findByUser(int userId) throws SQLException;

    /** One recipe by id, or null if it does not exist. */
    Recipe findById(int id) throws SQLException;

    /** Saves a new recipe with status PENDING and returns its id. */
    int create(String title, String ingredients, String instructions, int userId) throws SQLException;

    /** Saves a new recipe (with optional photo path) with status PENDING and returns its id. */
    int create(String title, String ingredients, String instructions, String photoPath, int userId)
            throws SQLException;

    /**
     * Saves a new recipe with status PENDING on an existing connection (for transactions) and returns its id.
     *
     * @param connection   open transactional connection (not closed by this method)
     * @param title        recipe title
     * @param ingredients  recipe ingredients
     * @param instructions recipe instructions
     * @param userId       author user id
     * @return generated recipe id, or {@code -1} if no key was returned
     * @throws SQLException if a database error occurs
     */
    int create(Connection connection, String title, String ingredients, String instructions, int userId)
            throws SQLException;

    /**
     * Saves a new recipe (with optional photo path) with status PENDING on an existing connection
     * (for transactions) and returns its id.
     */
    int create(Connection connection, String title, String ingredients, String instructions,
               String photoPath, int userId) throws SQLException;

    /** Number of approved recipes. */
    int countApproved() throws SQLException;

    /** Recipes with the given status, newest first. */
    List<Recipe> findByStatus(String status) throws SQLException;

    /**
     * Updates a recipe's moderation status on an existing connection (for transactions).
     *
     * @param recipeId   target recipe id
     * @param status     new status ({@code PENDING}, {@code APPROVED}, or {@code REJECTED})
     * @param connection open transactional connection (not closed by this method)
     * @return number of rows updated ({@code 1} if found, {@code 0} otherwise)
     * @throws SQLException if a database error occurs
     */
    int updateStatus(int recipeId, String status, Connection connection) throws SQLException;

    /** Counts recipes grouped by status (keys: PENDING, APPROVED, REJECTED). */
    Map<String, Integer> countByStatus() throws SQLException;
}
