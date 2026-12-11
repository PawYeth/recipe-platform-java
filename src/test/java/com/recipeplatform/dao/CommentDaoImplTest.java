package com.recipeplatform.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.recipeplatform.TestDb;
import com.recipeplatform.model.Comment;
import java.sql.SQLException;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests for {@link CommentDaoImpl} against a temporary SQLite database. */
class CommentDaoImplTest {

    private TestDb testDb;
    private CommentDao commentDao;
    private int userId;
    private int recipeId;

    @BeforeEach
    void setUp() throws Exception {
        testDb = TestDb.create();
        UserDao userDao = new UserDaoImpl();
        RecipeDao recipeDao = new RecipeDaoImpl();
        commentDao = new CommentDaoImpl();

        userId = userDao.create("Commenter", "commenter@example.com", "h", "USER");
        recipeId = recipeDao.create("Salad", "Lettuce\nOil", "Toss.", userId);
    }

    @AfterEach
    void tearDown() throws Exception {
        testDb.close();
    }

    @Test
    void createListNewestFirstAndDelete() throws SQLException {
        int c1 = commentDao.create(recipeId, userId, "First comment");
        int c2 = commentDao.create(recipeId, userId, "Second comment");
        assertTrue(c1 > 0 && c2 > c1);

        List<Comment> comments = commentDao.findByRecipe(recipeId);
        assertEquals(2, comments.size());
        assertEquals("Second comment", comments.get(0).getContent());
        assertEquals("First comment", comments.get(1).getContent());
        assertEquals("Commenter", comments.get(0).getAuthorName());

        assertNotNull(commentDao.findById(c1));
        assertEquals(1, commentDao.delete(c1));
        assertNull(commentDao.findById(c1));
        assertEquals(1, commentDao.findByRecipe(recipeId).size());
    }
}
