package com.recipeplatform.dao;

import com.recipeplatform.model.User;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;

/** Database operations for users. Servlets depend on this interface, not on JDBC. */
public interface UserDao {

    /** Returns the user with this email, or null if there is none. */
    User findByEmail(String email) throws SQLException;

    /** Returns the user with this id, or null if there is none. */
    User findById(int id) throws SQLException;

    /** Inserts a new user and returns the generated id. */
    int create(String name, String email, String passwordHash, String role) throws SQLException;

    /**
     * Inserts a new user on an existing connection (for transactions) and returns the generated id.
     *
     * @param connection   open transactional connection (not closed by this method)
     * @param name         user's display name
     * @param email        unique email address
     * @param passwordHash salted password hash
     * @param role         user role ({@code USER} or {@code ADMIN})
     * @return generated user id, or {@code -1} if no key was returned
     * @throws SQLException if a database error occurs
     */
    int create(Connection connection, String name, String email, String passwordHash, String role) throws SQLException;

    /** Updates the display name for an existing user. */
    int updateName(int userId, String name) throws SQLException;

    /** Updates the display name for an existing user on an existing connection (for transactions). */
    int updateName(Connection connection, int userId, String name) throws SQLException;

    /** Updates the stored password hash for an existing user (e.g., transparent rehash on login). */
    void updatePasswordHash(int userId, String passwordHash) throws SQLException;

    /** Updates the stored password hash for an existing user on an existing connection (for transactions). */
    int updatePasswordHash(Connection connection, int userId, String passwordHash) throws SQLException;

    /** Number of registered users. */
    int count() throws SQLException;

    /** All registered users ordered by id ascending. */
    List<User> findAll() throws SQLException;
}
