package com.recipeplatform.filter;

import com.recipeplatform.model.User;
import com.recipeplatform.util.HtmlUtil;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Locale;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;
import javax.servlet.http.Part;

/**
 * Synchronizer-token CSRF protection filter.
 * <p>
 * Ensures every active browser session has a random 32-byte URL-safe Base64 token and validates
 * every {@code POST} request against that session token using constant-time comparison.
 * Supports standard form submissions ({@code _csrf} parameter), multipart forms ({@code _csrf}
 * part or {@code X-CSRF-Token} header), and AJAX requests ({@code X-CSRF-Token} header).
 */
public class CsrfFilter implements Filter {

    public static final String TOKEN_PARAM = "_csrf";
    public static final String TOKEN_HEADER = "X-CSRF-Token";
    public static final String SESSION_ATTR = "_csrf";

    private static final int TOKEN_BYTES = 32;
    private static final int MAX_MULTIPART_TOKEN_BYTES = 256;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Override
    public void init(FilterConfig filterConfig) {
        // no set-up needed
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        if ("POST".equalsIgnoreCase(req.getMethod())) {
            if (req.getCharacterEncoding() == null) {
                req.setCharacterEncoding("UTF-8");
            }
            HttpSession session = req.getSession(false);
            String expected = session == null ? null : asNonEmptyString(session.getAttribute(SESSION_ATTR));
            String submitted = extractSubmittedToken(req);

            if (!constantTimeEquals(expected, submitted)) {
                sendForbidden(req, resp);
                return;
            }
            chain.doFilter(request, response);
            return;
        }

        // Ensure a session and CSRF token exist before GET pages (including /login and /signup) render
        if ("GET".equalsIgnoreCase(req.getMethod()) && !isStaticAsset(req)) {
            getOrCreateToken(req);
        }

        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
        // nothing to release
    }

    /** Generates a new 32-byte random URL-safe Base64 CSRF token. */
    public static String generateToken() {
        byte[] bytes = new byte[TOKEN_BYTES];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    /** Returns the session's CSRF token, creating a session and token if none exists yet. */
    public static String getOrCreateToken(HttpServletRequest req) {
        if (req == null) {
            return "";
        }
        HttpSession session = req.getSession(true);
        String existing = asNonEmptyString(session.getAttribute(SESSION_ATTR));
        if (existing != null) {
            return existing;
        }
        String token = generateToken();
        session.setAttribute(SESSION_ATTR, token);
        return token;
    }

    /** Generates and stores a fresh CSRF token in the given session (e.g. after session rotation). */
    public static String rotateToken(HttpSession session) {
        if (session == null) {
            return "";
        }
        String token = generateToken();
        session.setAttribute(SESSION_ATTR, token);
        return token;
    }

    private static String extractSubmittedToken(HttpServletRequest req) {
        String headerToken = asNonEmptyString(req.getHeader(TOKEN_HEADER));
        if (headerToken != null) {
            return headerToken;
        }
        if (isMultipart(req)) {
            try {
                Part part = req.getPart(TOKEN_PARAM);
                if (part != null) {
                    String partToken = asNonEmptyString(readPartValue(part));
                    if (partToken != null) {
                        return partToken;
                    }
                }
            } catch (IllegalStateException | ServletException | IOException e) {
                // Fall back to getParameter below; if unavailable, validation safely rejects with 403.
            }
        }
        return asNonEmptyString(req.getParameter(TOKEN_PARAM));
    }

    private static boolean isMultipart(HttpServletRequest req) {
        String contentType = req.getContentType();
        return contentType != null && contentType.toLowerCase(Locale.ROOT).startsWith("multipart/form-data");
    }

    private static String readPartValue(Part part) throws IOException {
        if (part.getSize() > MAX_MULTIPART_TOKEN_BYTES) {
            return null;
        }
        try (InputStream in = part.getInputStream();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            byte[] buf = new byte[128];
            int total = 0;
            int read;
            while ((read = in.read(buf)) != -1) {
                total += read;
                if (total > MAX_MULTIPART_TOKEN_BYTES) {
                    return null;
                }
                out.write(buf, 0, read);
            }
            return out.toString(StandardCharsets.UTF_8);
        }
    }

    private static boolean isStaticAsset(HttpServletRequest req) {
        String uri = req.getRequestURI();
        if (uri == null) {
            return false;
        }
        String contextPath = req.getContextPath();
        String path = (contextPath != null && !contextPath.isEmpty() && uri.startsWith(contextPath))
                ? uri.substring(contextPath.length())
                : uri;
        return path.startsWith("/css/") || "/favicon.ico".equals(path);
    }

    private static boolean constantTimeEquals(String expected, String submitted) {
        if (expected == null || submitted == null) {
            return false;
        }
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                submitted.getBytes(StandardCharsets.UTF_8));
    }

    private static String asNonEmptyString(Object value) {
        if (!(value instanceof String)) {
            return null;
        }
        String str = ((String) value).trim();
        return str.isEmpty() ? null : str;
    }

    private static void sendForbidden(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
        resp.setContentType("text/html;charset=UTF-8");
        resp.setCharacterEncoding("UTF-8");

        HttpSession session = req.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("user");

        String body = "<div class=\"form-card\">"
                + "<h1>403 &ndash; Forbidden</h1>"
                + HtmlUtil.alert("error", "Invalid or missing security token. Please reload the page and try again.")
                + "<p class=\"muted\">For your security, form submissions require a valid session token.</p>"
                + "<p><a class=\"btn btn-primary\" href=\"/home\">Return to Home</a></p>"
                + "</div>";
        resp.getWriter().write(HtmlUtil.page(req, "Forbidden", user, body));
    }
}
