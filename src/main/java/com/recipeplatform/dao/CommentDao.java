package com.recipeplatform.dao;

import com.recipeplatform.model.Comment;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Database operations for recipe comments. */
public interface CommentDao {

    /** Saves a new comment and returns its generated id. */
    int create(int recipeId, int userId, String content) throws SQLException;

    /**
     * Saves a new comment on an existing connection (for transactions) and returns its id.
     *
     * @param connection open transactional connection (not closed by this method)
     * @param recipeId   target recipe id
     * @param userId     author user id
     * @param content    comment text
     * @return generated comment id, or {@code -1} if no key was returned
     * @throws SQLException if a database error occurs
     */
    int create(Connection connection, int recipeId, int userId, String content) throws SQLException;

    /** Returns all comments for a recipe joined with author name, newest first. */
    List<Comment> findByRecipe(int recipeId) throws SQLException;

    /** Returns one comment by id, or null if it does not exist. */
    Comment findById(int id) throws SQLException;

    /** Deletes a comment by id and returns the number of rows deleted. */
    int delete(int id) throws SQLException;

    /**
     * Deletes a comment by id on an existing connection (for transactions).
     *
     * @param connection open transactional connection (not closed by this method)
     * @param id         comment id
     * @return number of rows deleted
     * @throws SQLException if a database error occurs
     */
    int delete(Connection connection, int id) throws SQLException;
}
