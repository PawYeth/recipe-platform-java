package com.recipeplatform.servlet;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.contains;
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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Integration tests for {@link SignupServlet} using Mockito and a temporary SQLite database. */
class SignupServletTest {

    private TestDb testDb;
    private UserDao userDao;
    private SignupServlet servlet;

    @BeforeEach
    void setUp() throws Exception {
        testDb = TestDb.create();
        userDao = new UserDaoImpl();
        servlet = new SignupServlet();
    }

    @AfterEach
    void tearDown() throws Exception {
        testDb.close();
    }

    @Test
    void validSignupCreatesUserAndRedirectsToLogin() throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);

        when(req.getParameter("name")).thenReturn("New Baker");
        when(req.getParameter("email")).thenReturn("NewBaker@Example.com");
        when(req.getParameter("password")).thenReturn("secret123");
        when(req.getParameter("confirm")).thenReturn("secret123");

        servlet.doPost(req, resp);

        verify(resp).sendRedirect(contains("/login?msg="));
        User created = userDao.findByEmail("newbaker@example.com");
        assertNotNull(created);
        assertEquals("New Baker", created.getName());
        assertEquals("USER", created.getRole());
        assertTrue(PasswordUtil.verify("secret123", created.getPasswordHash()));
    }

    @Test
    void invalidEmailShortPasswordMismatchAndDuplicateEmailAreRejected() throws Exception {
        String badEmail = submitInvalid("Alice", "not-an-email", "secret123", "secret123");
        assertTrue(badEmail.contains("valid email"));

        String shortPass = submitInvalid("Alice", "alice@example.com", "12345", "12345");
        assertTrue(shortPass.contains("at least 6 characters"));

        String mismatch = submitInvalid("Alice", "alice@example.com", "secret123", "different");
        assertTrue(mismatch.contains("do not match"));

        assertNull(userDao.findByEmail("alice@example.com"));

        userDao.create("Existing", "existing@example.com", "h", "USER");
        String duplicate = submitInvalid("Existing", "existing@example.com", "secret123", "secret123");
        assertTrue(duplicate.contains("already exists"));
        assertEquals(1, userDao.count());
    }

    private String submitInvalid(String name, String email, String pass, String confirm) throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        HttpSession session = mock(HttpSession.class);
        StringWriter html = new StringWriter();

        when(req.getParameter("name")).thenReturn(name);
        when(req.getParameter("email")).thenReturn(email);
        when(req.getParameter("password")).thenReturn(pass);
        when(req.getParameter("confirm")).thenReturn(confirm);
        when(req.getSession(false)).thenReturn(null);
        when(req.getSession(true)).thenReturn(session);
        when(session.getAttribute(CsrfFilter.SESSION_ATTR)).thenReturn("tok");
        when(resp.getWriter()).thenReturn(new PrintWriter(html));

        servlet.doPost(req, resp);

        verify(resp, never()).sendRedirect(contains("/login"));
        return html.toString();
    }
}
