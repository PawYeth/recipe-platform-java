package com.recipeplatform.util;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;

/**
 * Database connectivity (JDBC). Every DAO gets its connections from here,
 * so the database location and connection PRAGMAs are configured in one place.
 */
public final class DBUtil {

    /** System property name used to override the default SQLite JDBC URL. */
    public static final String URL_PROPERTY = "recipe.db.url";

    /** Default JDBC URL pointing to recipe.db in the working directory. */
    private static final String DEFAULT_URL = "jdbc:sqlite:recipe.db";

    /** Timeout (in milliseconds) to wait when the SQLite database file is locked. */
    private static final int BUSY_TIMEOUT_MS = 5000;

    static {
        try {
            // Loads the SQLite JDBC driver
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("SQLite JDBC driver not found on the classpath", e);
        }
    }

    private DBUtil() {
    }

    /**
     * Returns the configured JDBC URL from the {@code recipe.db.url} system property,
     * falling back to {@code jdbc:sqlite:recipe.db} when unset or blank.
     *
     * @return the JDBC URL to use for new connections
     */
    public static String getUrl() {
        String configured = System.getProperty(URL_PROPERTY);
        return (configured == null || configured.isBlank()) ? DEFAULT_URL : configured.trim();
    }

    /**
     * Opens a new connection with foreign keys and busy timeout enabled.
     * Callers close it with try-with-resources.
     *
     * @return an open JDBC connection
     * @throws SQLException if opening or configuring the connection fails
     */
    public static Connection getConnection() throws SQLException {
        Connection connection = DriverManager.getConnection(getUrl());
        // SQLite ignores foreign keys unless switched on for each connection;
        // busy_timeout prevents immediate SQLITE_BUSY errors under concurrent access.
        try (Statement st = connection.createStatement()) {
            st.execute("PRAGMA foreign_keys = ON");
            st.execute("PRAGMA busy_timeout = " + BUSY_TIMEOUT_MS);
        } catch (SQLException e) {
            try {
                connection.close();
            } catch (SQLException suppressed) {
                e.addSuppressed(suppressed);
            }
            throw e;
        }
        return connection;
    }
}
