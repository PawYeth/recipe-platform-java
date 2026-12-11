package com.recipeplatform.filter;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.io.PrintWriter;
import java.io.StringWriter;
import javax.servlet.FilterChain;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link CsrfFilter}. */
class CsrfFilterTest {

    private final CsrfFilter filter = new CsrfFilter();

    @Test
    void postWithoutTokenIsRejectedWith403() throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        HttpSession session = mock(HttpSession.class);
        StringWriter body = new StringWriter();

        when(req.getMethod()).thenReturn("POST");
        when(req.getSession(false)).thenReturn(session);
        when(req.getSession(true)).thenReturn(session);
        when(session.getAttribute(CsrfFilter.SESSION_ATTR)).thenReturn("expected-token");
        when(req.getParameter(CsrfFilter.TOKEN_PARAM)).thenReturn(null);
        when(resp.getWriter()).thenReturn(new PrintWriter(body));

        filter.doFilter(req, resp, chain);

        verify(resp).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(chain, never()).doFilter(req, resp);
        assertTrue(body.toString().contains("403"));
    }

    @Test
    void postWithWrongTokenIsRejectedWith403() throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        HttpSession session = mock(HttpSession.class);
        StringWriter body = new StringWriter();

        when(req.getMethod()).thenReturn("POST");
        when(req.getSession(false)).thenReturn(session);
        when(req.getSession(true)).thenReturn(session);
        when(session.getAttribute(CsrfFilter.SESSION_ATTR)).thenReturn("expected-token");
        when(req.getParameter(CsrfFilter.TOKEN_PARAM)).thenReturn("wrong-token");
        when(resp.getWriter()).thenReturn(new PrintWriter(body));

        filter.doFilter(req, resp, chain);

        verify(resp).setStatus(HttpServletResponse.SC_FORBIDDEN);
        verify(chain, never()).doFilter(req, resp);
    }

    @Test
    void postWithValidParamOrHeaderTokenPasses() throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        HttpSession session = mock(HttpSession.class);

        when(req.getMethod()).thenReturn("POST");
        when(req.getSession(false)).thenReturn(session);
        when(session.getAttribute(CsrfFilter.SESSION_ATTR)).thenReturn("valid-token-123");
        when(req.getParameter(CsrfFilter.TOKEN_PARAM)).thenReturn("valid-token-123");

        filter.doFilter(req, resp, chain);

        verify(chain).doFilter(req, resp);
        verify(resp, never()).setStatus(HttpServletResponse.SC_FORBIDDEN);

        // Also accepts X-CSRF-Token header
        HttpServletRequest headerReq = mock(HttpServletRequest.class);
        HttpServletResponse headerResp = mock(HttpServletResponse.class);
        FilterChain headerChain = mock(FilterChain.class);
        when(headerReq.getMethod()).thenReturn("POST");
        when(headerReq.getSession(false)).thenReturn(session);
        when(headerReq.getHeader(CsrfFilter.TOKEN_HEADER)).thenReturn("valid-token-123");

        filter.doFilter(headerReq, headerResp, headerChain);
        verify(headerChain).doFilter(headerReq, headerResp);
    }

    @Test
    void getRequestPassesAndEnsuresSessionToken() throws Exception {
        HttpServletRequest req = mock(HttpServletRequest.class);
        HttpServletResponse resp = mock(HttpServletResponse.class);
        FilterChain chain = mock(FilterChain.class);
        HttpSession session = mock(HttpSession.class);

        when(req.getMethod()).thenReturn("GET");
        when(req.getRequestURI()).thenReturn("/login");
        when(req.getSession(true)).thenReturn(session);
        when(session.getAttribute(CsrfFilter.SESSION_ATTR)).thenReturn(null);

        filter.doFilter(req, resp, chain);

        verify(session).setAttribute(eq(CsrfFilter.SESSION_ATTR), anyString());
        verify(chain).doFilter(req, resp);
    }
}
