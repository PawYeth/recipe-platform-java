package com.recipeplatform.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.recipeplatform.TestDb;
import com.recipeplatform.util.DBUtil;
import com.recipeplatform.util.TransactionUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests verifying foreign-key cascades, CHECK constraints, and transaction rollback. */
class DatabaseIntegrityTest {

    private TestDb testDb;
    private UserDao userDao;
    private RecipeDao recipeDao;
    private RatingDao ratingDao;
    private CommentDao commentDao;
    private ActivityDao activityDao;

    @BeforeEach
    void setUp() throws Exception {
        testDb = TestDb.create();
        userDao = new UserDaoImpl();
        recipeDao = new RecipeDaoImpl();
        ratingDao = new RatingDaoImpl();
        commentDao = new CommentDaoImpl();
        activityDao = new ActivityDao();
    }

    @AfterEach
    void tearDown() throws Exception {
        testDb.close();
    }

    @Test
    void foreignKeyCascadesOnRecipeAndUserDelete() throws SQLException {
        int author = userDao.create("Author", "author@example.com", "h", "USER");
        int other = userDao.create("Other", "other@example.com", "h", "USER");

        int r1 = recipeDao.create("Dish One", "Salt", "Cook", author);
        int r2 = recipeDao.create("Dish Two", "Pepper", "Cook", author);

        ratingDao.upsert(r1, other, 5);
        int c1 = commentDao.create(r1, other, "Yum");
        ratingDao.upsert(r2, other, 4);
        int c2 = commentDao.create(r2, other, "Nice");
        activityDao.log(author, "SIGNUP", "Created account");

        // Deleting a recipe cascades to its ratings and comments
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM recipes WHERE id = ?")) {
            ps.setInt(1, r1);
            assertEquals(1, ps.executeUpdate());
        }
        assertNull(recipeDao.findById(r1));
        assertEquals(0, ratingDao.countForRecipe(r1));
        assertNull(commentDao.findById(c1));
        assertEquals(1, ratingDao.countForRecipe(r2));

        // Deleting the author cascades to remaining recipes, ratings, comments, and activity
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("DELETE FROM users WHERE id = ?")) {
            ps.setInt(1, author);
            assertEquals(1, ps.executeUpdate());
        }
        assertNull(recipeDao.findById(r2));
        assertEquals(0, ratingDao.countForRecipe(r2));
        assertNull(commentDao.findById(c2));
        assertEquals(0, countTableRows("user_activity"));
    }

    @Test
    void checkConstraintsRejectInvalidRoleStatusAndStars() throws SQLException {
        int userId = userDao.create("User", "u@example.com", "h", "USER");
        int raterId = userDao.create("Rater", "r@example.com", "h", "USER");
        int recipeId = recipeDao.create("Tea", "Water", "Steep", userId);

        assertThrows(SQLException.class, () ->
                userDao.create("BadRole", "badrole@example.com", "h", "SUPERUSER"));

        assertThrows(SQLException.class, () ->
                TransactionUtil.run(conn -> recipeDao.updateStatus(recipeId, "ARCHIVED", conn)));

        assertThrows(SQLException.class, () -> ratingDao.upsert(recipeId, raterId, 0));
        assertThrows(SQLException.class, () -> ratingDao.upsert(recipeId, raterId, 6));
    }

    @Test
    void transactionRollbackLeavesNoPartialRows() throws SQLException {
        int userId = userDao.create("Chef", "tx@example.com", "h", "USER");

        assertThrows(SQLException.class, () -> TransactionUtil.run(conn -> {
            recipeDao.create(conn, "Rolled Back Recipe", "Flour", "Mix", userId);
            // Violates FOREIGN KEY (user_id) REFERENCES users (id)
            activityDao.log(conn, 999999, "RECIPE_SUBMITTED", "Should roll back");
        }));

        assertTrue(recipeDao.findByUser(userId).isEmpty());
        assertEquals(0, countTableRows("recipes"));
        assertEquals(0, countTableRows("user_activity"));
    }

    private int countTableRows(String table) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM " + table);
             ResultSet rs = ps.executeQuery()) {
            return rs.next() ? rs.getInt(1) : 0;
        }
    }
}
