package com.recipeplatform.filter;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.recipeplatform.model.User;
import java.io.PrintWriter;
import java.io.StringWriter;
import javax.servlet.FilterChain;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link AdminFilter}. */
class AdminFilterTest {

    private final AdminFilter filter = new AdminFilter();

    @Test
    void anonymousUserIsRedirectedToLogin() throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);

        when(req.getSession(false)).thenReturn(null);

        filter.doFilter(req, resp, chain);

        verify(resp).sendRedirect(contains("/login"));
        verify(chain, never()).doFilter(req, resp);
    }

    @Test
    void regularUserReceives403Forbidden() throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        HttpSession session = mock(HttpSession.class);
        User regular = new User(2, "Chef", "chef@example.com", "h", "USER", "2026-01-01");

        StringWriter body = new StringWriter();
        when(req.getSession(false)).thenReturn(session);
        when(req.getSession(true)).thenReturn(session);
        when(session.getAttribute("user")).thenReturn(regular);
        when(session.getAttribute(CsrfFilter.SESSION_ATTR)).thenReturn("tok");
        when(resp.getWriter()).thenReturn(new PrintWriter(body));

        filter.doFilter(req, resp, chain);

        verify(resp).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(chain, never()).doFilter(req, resp);
        assertTrue(body.toString().contains("403"));
    }

    @Test
    void adminUserPassesThrough() throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        HttpSession session = mock(HttpSession.class);
        User admin = new User(1, "Admin", "admin@example.com", "h", "ADMIN", "2026-01-01");

        when(req.getSession(false)).thenReturn(session);
        when(session.getAttribute("user")).thenReturn(admin);

        filter.doFilter(req, resp, chain);

        verify(chain).doFilter(req, resp);
        verify(resp, never()).setStatus(HttpServletResponse.SC_FORBIDDEN);
    }
}
