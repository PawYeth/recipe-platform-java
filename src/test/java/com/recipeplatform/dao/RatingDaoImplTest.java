package com.recipeplatform.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.recipeplatform.TestDb;
import com.recipeplatform.model.Rating;
import java.sql.SQLException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests for {@link RatingDaoImpl} against a temporary SQLite database. */
class RatingDaoImplTest {

    private TestDb testDb;
    private RatingDao ratingDao;
    private int rater1;
    private int rater2;
    private int recipeId;

    @BeforeEach
    void setUp() throws Exception {
        testDb = TestDb.create();
        UserDao userDao = new UserDaoImpl();
        RecipeDao recipeDao = new RecipeDaoImpl();
        ratingDao = new RatingDaoImpl();

        int authorId = userDao.create("Author", "author@example.com", "h", "USER");
        rater1 = userDao.create("Rater One", "r1@example.com", "h", "USER");
        rater2 = userDao.create("Rater Two", "r2@example.com", "h", "USER");
        recipeId = recipeDao.create("Soup", "Water\nSalt", "Boil.", authorId);
    }

    @AfterEach
    void tearDown() throws Exception {
        testDb.close();
    }

    @Test
    void upsertEnforcesOneRatingPerUserAndComputesAverageAndCount() throws SQLException {
        assertEquals(0, ratingDao.countForRecipe(recipeId));
        assertEquals(0.0, ratingDao.averageForRecipe(recipeId), 0.0001);
        assertNull(ratingDao.findByRecipeAndUser(recipeId, rater1));

        ratingDao.upsert(recipeId, rater1, 2);
        Rating found = ratingDao.findByRecipeAndUser(recipeId, rater1);
        assertNotNull(found);
        assertEquals(2, found.getStars());
        assertEquals(1, ratingDao.countForRecipe(recipeId));
        assertEquals(2.0, ratingDao.averageForRecipe(recipeId), 0.0001);

        // Upserting the same user updates rather than inserting a second row
        ratingDao.upsert(recipeId, rater1, 5);
        assertEquals(1, ratingDao.countForRecipe(recipeId));
        assertEquals(5, ratingDao.findByRecipeAndUser(recipeId, rater1).getStars());

        ratingDao.upsert(recipeId, rater2, 4);
        assertEquals(2, ratingDao.countForRecipe(recipeId));
        assertEquals(4.5, ratingDao.averageForRecipe(recipeId), 0.0001);
    }
}
