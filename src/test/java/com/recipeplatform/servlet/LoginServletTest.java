package com.recipeplatform.servlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.recipeplatform.TestDb;
import com.recipeplatform.dao.UserDao;
import com.recipeplatform.dao.UserDaoImpl;
import com.recipeplatform.filter.CsrfFilter;
import com.recipeplatform.model.User;
import com.recipeplatform.util.PasswordUtil;
import java.io.PrintWriter;
import java.io.StringWriter;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests for {@link LoginServlet} using Mockito and a temporary SQLite database. */
class LoginServletTest {

    private static String sharedHash;

    private TestDb testDb;
    private UserDao userDao;
    private LoginServlet servlet;

    @BeforeAll
    static void initHash() {
        sharedHash = PasswordUtil.hash("password123");
    }

    @BeforeEach
    void setUp() throws Exception {
        testDb = TestDb.create();
        userDao = new UserDaoImpl();
        userDao.create("Chef Mario", "user1@recipe.com", sharedHash, "USER");
        servlet = new LoginServlet();
    }

    @AfterEach
    void tearDown() throws Exception {
        testDb.close();
    }

    @Test
    void validLoginSetsSessionUserRotatesSessionAndRedirectsToDashboard() throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        HttpSession oldSession = mock(HttpSession.class);
        HttpSession newSession = mock(HttpSession.class);

        when(req.getParameter("email")).thenReturn("  USER1@recipe.com ");
        when(req.getParameter("password")).thenReturn("password123");
        when(req.getSession(false)).thenReturn(oldSession);
        when(req.getSession(true)).thenReturn(newSession);

        servlet.doPost(req, resp);

        verify(oldSession).invalidate();
        verify(newSession).setAttribute(
                eq(BaseServlet.SESSION_USER),
                argThat(u -> u instanceof User && "user1@recipe.com".equals(((User) u).getEmail())));
        verify(newSession).setAttribute(eq(CsrfFilter.SESSION_ATTR), anyString());
        verify(resp).sendRedirect("/dashboard");
    }

    @Test
    void wrongPasswordAndUnknownEmailFailWithIdenticalGenericError() throws Exception {
        String wrongPassHtml = attemptLogin("user1@recipe.com", "wrong-pass");
        String unknownEmailHtml = attemptLogin("nobody@recipe.com", "password123");

        String expectedAlert = "<div class=\"alert alert-error\">Incorrect email or password.</div>";
        assertEquals(true, wrongPassHtml.contains(expectedAlert));
        assertEquals(true, unknownEmailHtml.contains(expectedAlert));

        // Only the echoed email input differs; neither reveals whether the email exists
        String normalizedWrong = wrongPassHtml.replace("user1@recipe.com", "EMAIL");
        String normalizedUnknown = unknownEmailHtml.replace("nobody@recipe.com", "EMAIL");
        assertEquals(normalizedWrong, normalizedUnknown);
        assertNotEquals(wrongPassHtml, unknownEmailHtml);
    }

    private String attemptLogin(String email, String password) throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        StringWriter html = new StringWriter();

        when(req.getParameter("email")).thenReturn(email);
        when(req.getParameter("password")).thenReturn(password);
        when(req.getSession(false)).thenReturn(null);
        when(req.getSession(true)).thenReturn(session);
        when(session.getAttribute(CsrfFilter.SESSION_ATTR)).thenReturn("csrf-tok");
        when(resp.getWriter()).thenReturn(new PrintWriter(html));

        servlet.doPost(req, resp);

        verify(resp, never()).sendRedirect("/dashboard");
        return html.toString();
    }
}
