package com.recipeplatform.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.recipeplatform.TestDb;
import com.recipeplatform.model.Recipe;
import com.recipeplatform.util.TransactionUtil;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests for {@link RecipeDaoImpl} against a temporary SQLite database. */
class RecipeDaoImplTest {

    private TestDb testDb;
    private UserDao userDao;
    private RecipeDao recipeDao;
    private int userId;

    @BeforeEach
    void setUp() throws Exception {
        testDb = TestDb.create();
        userDao = new UserDaoImpl();
        recipeDao = new RecipeDaoImpl();
        userId = userDao.create("Chef", "chef@example.com", "hash", "USER");
    }

    @AfterEach
    void tearDown() throws Exception {
        testDb.close();
    }

    @Test
    void createDefaultsToPendingAndModerationFiltersApproved() throws SQLException {
        int r1 = recipeDao.create("Garlic Pasta", "Spaghetti\nGarlic\nOlive oil", "Boil and toss.", userId);
        int r2 = recipeDao.create("Tomato Soup", "Tomatoes\nBasil\nCream", "Simmer and blend.", userId);
        int r3 = recipeDao.create("Burnt Toast", "Bread", "Overcook.", userId);

        Recipe created = recipeDao.findById(r1);
        assertNotNull(created);
        assertEquals("PENDING", created.getStatus());
        assertEquals("Chef", created.getAuthorName());

        assertTrue(recipeDao.findApproved(null).isEmpty());
        assertEquals(0, recipeDao.countApproved());

        TransactionUtil.run(conn -> {
            assertEquals(1, recipeDao.updateStatus(r1, "APPROVED", conn));
            assertEquals(1, recipeDao.updateStatus(r2, "APPROVED", conn));
            assertEquals(1, recipeDao.updateStatus(r3, "REJECTED", conn));
        });

        assertEquals(2, recipeDao.countApproved());
        List<Recipe> approved = recipeDao.findApproved(null);
        assertEquals(2, approved.size());
        assertEquals("Tomato Soup", approved.get(0).getTitle());
        assertEquals("Garlic Pasta", approved.get(1).getTitle());

        List<Recipe> byTitle = recipeDao.findApproved("pasta");
        assertEquals(1, byTitle.size());
        assertEquals(r1, byTitle.get(0).getId());

        List<Recipe> byIngredient = recipeDao.findApproved("basil");
        assertEquals(1, byIngredient.size());
        assertEquals(r2, byIngredient.get(0).getId());

        List<Recipe> byUser = recipeDao.findByUser(userId);
        assertEquals(3, byUser.size());

        Map<String, Integer> counts = recipeDao.countByStatus();
        assertEquals(0, counts.getOrDefault("PENDING", 0));
        assertEquals(2, counts.get("APPROVED"));
        assertEquals(1, counts.get("REJECTED"));
    }
}
