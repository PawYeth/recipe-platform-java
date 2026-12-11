package com.recipeplatform;

import com.recipeplatform.util.DBUtil;
import com.recipeplatform.util.DbInitListener;
import com.recipeplatform.util.UploadUtil;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.util.Comparator;
import java.util.stream.Stream;

/**
 * Reusable test helper that provisions an isolated temporary SQLite database
 * (and optional temporary upload directory) for tests without touching {@code recipe.db}
 * or {@code uploads/}.
 */
public final class TestDb implements AutoCloseable {

    private final Path dbFile;
    private final String previousDbUrl;
    private Path uploadDir;
    private String previousUploadDir;

    private TestDb(Path dbFile, String previousDbUrl) {
        this.dbFile = dbFile;
        this.previousDbUrl = previousDbUrl;
    }

    /**
     * Creates a fresh temporary SQLite database, sets {@code recipe.db.url} to it,
     * and initializes the schema via {@link DbInitListener#createTables(Connection)}.
     *
     * @return an {@link AutoCloseable} handle that restores properties and deletes temp files on close
     * @throws IOException  if creating the temp file or reading {@code schema.sql} fails
     * @throws SQLException if initializing the schema fails
     */
    public static TestDb create() throws IOException, SQLException {
        Path tempDb = Files.createTempFile("recipe-test-", ".db");
        String prev = System.getProperty(DBUtil.URL_PROPERTY);
        System.setProperty(DBUtil.URL_PROPERTY, "jdbc:sqlite:" + tempDb.toAbsolutePath());
        TestDb handle = new TestDb(tempDb, prev);
        try (Connection conn = DBUtil.getConnection()) {
            DbInitListener.createTables(conn);
        } catch (IOException | SQLException e) {
            handle.close();
            throw e;
        }
        return handle;
    }

    /**
     * Configures {@code recipe.upload.dir} to point at an isolated temporary directory
     * that is deleted when this handle is closed.
     *
     * @return the path to the temporary upload directory
     * @throws IOException if creating the temp directory fails
     */
    public Path useTempUploadDir() throws IOException {
        if (uploadDir == null) {
            previousUploadDir = System.getProperty(UploadUtil.UPLOAD_DIR_PROPERTY);
            uploadDir = Files.createTempDirectory("recipe-uploads-test-");
            System.setProperty(UploadUtil.UPLOAD_DIR_PROPERTY, uploadDir.toAbsolutePath().toString());
        }
        return uploadDir;
    }

    /**
     * Returns the path to the temporary SQLite database file.
     *
     * @return temp database file path
     */
    public Path getDbFile() {
        return dbFile;
    }

    @Override
    public void close() throws IOException {
        restoreProperty(DBUtil.URL_PROPERTY, previousDbUrl);
        Files.deleteIfExists(dbFile);
        Files.deleteIfExists(Path.of(dbFile.toString() + "-wal"));
        Files.deleteIfExists(Path.of(dbFile.toString() + "-shm"));
        Files.deleteIfExists(Path.of(dbFile.toString() + "-journal"));

        if (uploadDir != null) {
            restoreProperty(UploadUtil.UPLOAD_DIR_PROPERTY, previousUploadDir);
            deleteDirectory(uploadDir);
            uploadDir = null;
        }
    }

    private static void restoreProperty(String key, String previousValue) {
        if (previousValue == null) {
            System.clearProperty(key);
        } else {
            System.setProperty(key, previousValue);
        }
    }

    private static void deleteDirectory(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        try (Stream<Path> walk = Files.walk(dir)) {
            for (Path path : walk.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
