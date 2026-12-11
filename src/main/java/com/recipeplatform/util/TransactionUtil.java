package com.recipeplatform.util;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Objects;

/**
 * Helper for executing database work inside a single JDBC transaction.
 * Opens one shared {@link Connection}, disables auto-commit, commits on success,
 * rolls back on any exception, and always restores auto-commit and closes the connection.
 */
public final class TransactionUtil {

    private TransactionUtil() {
    }

    /**
     * Unit of work that runs inside a transaction and returns a result.
     *
     * @param <T> result type returned by the transactional work
     */
    @FunctionalInterface
    public interface TransactionWork<T> {

        /**
         * Executes database operations using the given transactional connection.
         *
         * @param connection shared connection with auto-commit disabled
         * @return result of the operation
         * @throws SQLException if a database error occurs
         */
        T execute(Connection connection) throws SQLException;
    }

    /**
     * Unit of work that runs inside a transaction without returning a value.
     */
    @FunctionalInterface
    public interface TransactionTask {

        /**
         * Executes database operations using the given transactional connection.
         *
         * @param connection shared connection with auto-commit disabled
         * @throws SQLException if a database error occurs
         */
        void run(Connection connection) throws SQLException;
    }

    /**
     * Runs the given work inside a single database transaction and returns its result.
     *
     * @param work callback receiving the shared transactional connection
     * @param <T>  result type returned by the callback
     * @return the value returned by {@code work}
     * @throws SQLException if acquiring the connection, executing the work, or committing fails
     */
    public static <T> T execute(TransactionWork<T> work) throws SQLException {
        Objects.requireNonNull(work, "work must not be null");
        try (Connection connection = DBUtil.getConnection()) {
            boolean originalAutoCommit = connection.getAutoCommit();
            connection.setAutoCommit(false);
            Throwable primary = null;
            try {
                T result = work.execute(connection);
                connection.commit();
                return result;
            } catch (Throwable t) {
                primary = t;
                try {
                    connection.rollback();
                } catch (SQLException rollbackEx) {
                    t.addSuppressed(rollbackEx);
                }
                throw t;
            } finally {
                try {
                    connection.setAutoCommit(originalAutoCommit);
                } catch (SQLException autoCommitEx) {
                    if (primary != null) {
                        primary.addSuppressed(autoCommitEx);
                    } else {
                        throw autoCommitEx;
                    }
                }
            }
        }
    }

    /**
     * Runs the given task inside a single database transaction.
     *
     * @param task callback receiving the shared transactional connection
     * @throws SQLException if acquiring the connection, executing the task, or committing fails
     */
    public static void run(TransactionTask task) throws SQLException {
        Objects.requireNonNull(task, "task must not be null");
        execute(connection -> {
            task.run(connection);
            return null;
        });
    }
}
