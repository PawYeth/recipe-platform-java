package com.recipeplatform.servlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.recipeplatform.TestDb;
import com.recipeplatform.dao.RecipeDao;
import com.recipeplatform.dao.RecipeDaoImpl;
import com.recipeplatform.dao.UserDao;
import com.recipeplatform.dao.UserDaoImpl;
import com.recipeplatform.model.User;
import com.recipeplatform.util.DBUtil;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests for {@link AdminRecipeActionServlet} using Mockito and a temporary SQLite database. */
class AdminRecipeActionServletTest {

    private TestDb testDb;
    private RecipeDao recipeDao;
    private User admin;
    private int recipeId1;
    private int recipeId2;
    private AdminRecipeActionServlet servlet;

    @BeforeEach
    void setUp() throws Exception {
        testDb = TestDb.create();
        UserDao userDao = new UserDaoImpl();
        int adminId = userDao.create("Admin", "admin@recipe.com", "h", "ADMIN");
        int authorId = userDao.create("User", "user@recipe.com", "h", "USER");
        admin = userDao.findById(adminId);

        recipeDao = new RecipeDaoImpl();
        recipeId1 = recipeDao.create("Recipe One", "Flour", "Bake", authorId);
        recipeId2 = recipeDao.create("Recipe Two", "Sugar", "Mix", authorId);
        servlet = new AdminRecipeActionServlet();
    }

    @AfterEach
    void tearDown() throws Exception {
        testDb.close();
    }

    @Test
    void approveAndRejectUpdateStatusAndWriteActivityLog() throws Exception {
        performAction(recipeId1, "approve");
        assertEquals("APPROVED", recipeDao.findById(recipeId1).getStatus());
        assertActivityLogged(admin.getId(), "RECIPE_APPROVED", recipeId1);

        performAction(recipeId2, "reject");
        assertEquals("REJECTED", recipeDao.findById(recipeId2).getStatus());
        assertActivityLogged(admin.getId(), "RECIPE_REJECTED", recipeId2);
    }

    private void performAction(int recipeId, String action) throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);

        when(req.getSession(false)).thenReturn(session);
        when(session.getAttribute(BaseServlet.SESSION_USER)).thenReturn(admin);
        when(req.getParameter("id")).thenReturn(String.valueOf(recipeId));
        when(req.getParameter("action")).thenReturn(action);

        servlet.doPost(req, resp);

        verify(resp).sendRedirect(contains("/admin?msg="));
    }

    private void assertActivityLogged(int adminId, String expectedAction, int recipeId) throws Exception {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT details FROM user_activity WHERE user_id = ? AND action = ?")) {
            ps.setInt(1, adminId);
            ps.setString(2, expectedAction);
            try (ResultSet rs = ps.executeQuery()) {
                assertTrue(rs.next());
                assertTrue(rs.getString("details").contains("#" + recipeId));
            }
        }
    }
}
