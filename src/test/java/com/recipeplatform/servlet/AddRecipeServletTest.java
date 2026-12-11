package com.recipeplatform.servlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.recipeplatform.TestDb;
import com.recipeplatform.dao.RecipeDao;
import com.recipeplatform.dao.RecipeDaoImpl;
import com.recipeplatform.dao.UserDao;
import com.recipeplatform.dao.UserDaoImpl;
import com.recipeplatform.filter.CsrfFilter;
import com.recipeplatform.model.Recipe;
import com.recipeplatform.model.User;
import com.recipeplatform.util.DBUtil;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.util.List;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests for {@link AddRecipeServlet} using Mockito and a temporary SQLite database. */
class AddRecipeServletTest {

    private TestDb testDb;
    private RecipeDao recipeDao;
    private User author;
    private AddRecipeServlet servlet;

    @BeforeEach
    void setUp() throws Exception {
        testDb = TestDb.create();
        testDb.useTempUploadDir();
        UserDao userDao = new UserDaoImpl();
        int userId = userDao.create("Chef", "chef@example.com", "h", "USER");
        author = userDao.findById(userId);
        recipeDao = new RecipeDaoImpl();
        servlet = new AddRecipeServlet();
    }

    @AfterEach
    void tearDown() throws Exception {
        testDb.close();
    }

    @Test
    void validSubmissionCreatesPendingRecipeAndActivityRow() throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);

        when(req.getSession(false)).thenReturn(session);
        when(session.getAttribute(BaseServlet.SESSION_USER)).thenReturn(author);
        when(req.getPart("photo")).thenReturn(null);
        when(req.getParameter("title")).thenReturn("Garlic Bread");
        when(req.getParameter("ingredients")).thenReturn("Bread\nGarlic\nButter");
        when(req.getParameter("instructions")).thenReturn("Spread and bake.");

        servlet.doPost(req, resp);

        verify(resp).sendRedirect(contains("/dashboard?msg="));

        List<Recipe> recipes = recipeDao.findByUser(author.getId());
        assertEquals(1, recipes.size());
        Recipe created = recipes.get(0);
        assertEquals("Garlic Bread", created.getTitle());
        assertEquals("PENDING", created.getStatus());

        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT action, details FROM user_activity WHERE user_id = ?")) {
            ps.setInt(1, author.getId());
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertEquals("RECIPE_SUBMITTED", rs.getString("action"));
                assertTrue(rs.getString("details").contains("Garlic Bread"));
            }
        }
    }

    @Test
    void invalidInputIsRejectedWithoutSavingRecipe() throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        StringWriter html = new StringWriter();

        when(req.getSession(false)).thenReturn(session);
        when(req.getSession(true)).thenReturn(session);
        when(session.getAttribute(BaseServlet.SESSION_USER)).thenReturn(author);
        when(session.getAttribute(CsrfFilter.SESSION_ATTR)).thenReturn("tok");
        when(req.getPart("photo")).thenReturn(null);
        when(req.getParameter("title")).thenReturn("   ");
        when(req.getParameter("ingredients")).thenReturn("Salt");
        when(req.getParameter("instructions")).thenReturn("Cook");
        when(resp.getWriter()).thenReturn(new PrintWriter(html));

        servlet.doPost(req, resp);

        verify(resp, never()).sendRedirect(contains("/dashboard"));
        assertTrue(html.toString().contains("Please enter a title."));
        assertTrue(recipeDao.findByUser(author.getId()).isEmpty());
    }
}
