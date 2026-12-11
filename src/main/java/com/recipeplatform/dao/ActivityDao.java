package com.recipeplatform.dao;

import com.recipeplatform.util.DBUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.SQLException;

/** Writes entries to the user_activity table (SIGNUP, LOGIN, RECIPE_SUBMITTED). */
public class ActivityDao {

    /**
     * Best-effort logging for non-critical actions (such as LOGIN): opens its own connection
     * and logs any {@link SQLException} to {@code System.err} without failing the caller.
     *
     * @param userId  id of the acting user
     * @param action  action code (e.g. {@code LOGIN})
     * @param details optional description of the event
     */
    public void log(int userId, String action, String details) {
        try (Connection c = DBUtil.getConnection()) {
            log(c, userId, action, details);
        } catch (SQLException e) {
            System.err.println("Could not write activity log: " + e.getMessage());
        }
    }

    /**
     * Writes an activity entry using an existing connection so it participates in a transaction.
     * Any {@link SQLException} is thrown so the enclosing transaction can roll back.
     *
     * @param connection open transactional connection (not closed by this method)
     * @param userId     id of the acting user
     * @param action     action code (e.g. {@code SIGNUP}, {@code RECIPE_SUBMITTED})
     * @param details    optional description of the event
     * @throws SQLException if a database error occurs
     */
    public void log(Connection connection, int userId, String action, String details) throws SQLException {
        String sql = "INSERT INTO user_activity (user_id, action, details) VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, userId);
            ps.setString(2, action);
            ps.setString(3, details);
            ps.executeUpdate();
        }
    }
}
