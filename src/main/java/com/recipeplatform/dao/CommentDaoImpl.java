package com.recipeplatform.dao;

import com.recipeplatform.model.Comment;
import com.recipeplatform.util.DBUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/** JDBC implementation of CommentDao. */
public class CommentDaoImpl implements CommentDao {

    private static final String BASE_SELECT =
            "SELECT c.id AS id, c.recipe_id AS recipe_id, c.user_id AS user_id, "
                    + "c.content AS content, c.created_at AS created_at, u.name AS author "
                    + "FROM comments c JOIN users u ON u.id = c.user_id";

    @Override
    public int create(int recipeId, int userId, String content) throws SQLException {
        try (Connection c = DBUtil.getConnection()) {
            return create(c, recipeId, userId, content);
        }
    }

    @Override
    public int create(Connection connection, int recipeId, int userId, String content) throws SQLException {
        String sql = "INSERT INTO comments (recipe_id, user_id, content) VALUES (?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setInt(1, recipeId);
            ps.setInt(2, userId);
            ps.setString(3, content);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                return keys.next() ? keys.getInt(1) : -1;
            }
        }
    }

    @Override
    public List<Comment> findByRecipe(int recipeId) throws SQLException {
        String sql = BASE_SELECT + " WHERE c.recipe_id = ? ORDER BY c.created_at DESC, c.id DESC";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, recipeId);
            try (ResultSet rs = ps.executeQuery()) {
                List<Comment> list = new ArrayList<>();
                while (rs.next()) {
                    list.add(map(rs));
                }
                return list;
            }
        }
    }

    @Override
    public Comment findById(int id) throws SQLException {
        String sql = BASE_SELECT + " WHERE c.id = ?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? map(rs) : null;
            }
        }
    }

    @Override
    public int delete(int id) throws SQLException {
        try (Connection c = DBUtil.getConnection()) {
            return delete(c, id);
        }
    }

    @Override
    public int delete(Connection connection, int id) throws SQLException {
        String sql = "DELETE FROM comments WHERE id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate();
        }
    }

    private Comment map(ResultSet rs) throws SQLException {
        Comment comment = new Comment();
        comment.setId(rs.getInt("id"));
        comment.setRecipeId(rs.getInt("recipe_id"));
        comment.setUserId(rs.getInt("user_id"));
        comment.setAuthorName(rs.getString("author"));
        comment.setContent(rs.getString("content"));
        comment.setCreatedAt(rs.getString("created_at"));
        return comment;
    }
}
