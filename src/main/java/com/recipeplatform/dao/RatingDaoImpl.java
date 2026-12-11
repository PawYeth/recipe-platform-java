package com.recipeplatform.dao;

import com.recipeplatform.model.Rating;
import com.recipeplatform.util.DBUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** JDBC implementation of RatingDao. */
public class RatingDaoImpl implements RatingDao {

    @Override
    public void upsert(int recipeId, int userId, int stars) throws SQLException {
        try (Connection c = DBUtil.getConnection()) {
            upsert(c, recipeId, userId, stars);
        }
    }

    @Override
    public void upsert(Connection connection, int recipeId, int userId, int stars) throws SQLException {
        String sql = "INSERT INTO ratings (recipe_id, user_id, stars) VALUES (?, ?, ?) "
                + "ON CONFLICT(recipe_id, user_id) DO UPDATE SET stars = excluded.stars, "
                + "created_at = CURRENT_TIMESTAMP";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, recipeId);
            ps.setInt(2, userId);
            ps.setInt(3, stars);
            ps.executeUpdate();
        }
    }

    @Override
    public Rating findByRecipeAndUser(int recipeId, int userId) throws SQLException {
        String sql = "SELECT id, recipe_id, user_id, stars, created_at FROM ratings "
                + "WHERE recipe_id = ? AND user_id = ?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, recipeId);
            ps.setInt(2, userId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    return null;
                }
                Rating rating = new Rating();
                rating.setId(rs.getInt("id"));
                rating.setRecipeId(rs.getInt("recipe_id"));
                rating.setUserId(rs.getInt("user_id"));
                rating.setStars(rs.getInt("stars"));
                rating.setCreatedAt(rs.getString("created_at"));
                return rating;
            }
        }
    }

    @Override
    public double averageForRecipe(int recipeId) throws SQLException {
        String sql = "SELECT COALESCE(AVG(stars), 0) FROM ratings WHERE recipe_id = ?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, recipeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getDouble(1) : 0.0;
            }
        }
    }

    @Override
    public int countForRecipe(int recipeId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM ratings WHERE recipe_id = ?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, recipeId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : 0;
            }
        }
    }
}
