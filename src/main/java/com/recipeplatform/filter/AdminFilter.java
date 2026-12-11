package com.recipeplatform.filter;

import com.recipeplatform.model.User;
import com.recipeplatform.util.HtmlUtil;
import java.io.IOException;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import javax.servlet.Filter;
import javax.servlet.FilterChain;
import javax.servlet.FilterConfig;
import javax.servlet.ServletException;
import javax.servlet.ServletRequest;
import javax.servlet.ServletResponse;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * Protects all {@code /admin/*} routes: redirects unauthenticated visitors to {@code /login}
 * and returns a 403 Forbidden page when a logged-in non-admin user attempts access.
 */
public class AdminFilter implements Filter {

    @Override
    public void init(FilterConfig filterConfig) {
        // no set-up needed
    }

    @Override
    public void doFilter(ServletRequest request, ServletResponse response, FilterChain chain)
            throws IOException, ServletException {
        HttpServletRequest req = (HttpServletRequest) request;
        HttpServletResponse resp = (HttpServletResponse) response;

        HttpSession session = req.getSession(false);
        User user = session == null ? null : (User) session.getAttribute("user");

        if (user == null) {
            String message = URLEncoder.encode("Please log in first.", StandardCharsets.UTF_8);
            resp.sendRedirect("/login?err=" + message);
            return;
        }

        if (!user.isAdmin()) {
            sendForbidden(req, resp, user);
            return;
        }

        chain.doFilter(request, response);
    }

    @Override
    public void destroy() {
        // nothing to release
    }

    private static void sendForbidden(HttpServletRequest req, HttpServletResponse resp, User user)
            throws IOException {
        resp.setStatus(HttpServletResponse.SC_FORBIDDEN);
        resp.setContentType("text/html;charset=UTF-8");
        resp.setCharacterEncoding("UTF-8");

        String body = "<div class=\"form-card\">"
                + "<h1>403 &ndash; Forbidden</h1>"
                + HtmlUtil.alert("error", "You do not have permission to access this page.")
                + "<p class=\"muted\">Administrator privileges are required to view the admin area.</p>"
                + "<p><a class=\"btn btn-primary\" href=\"/home\">Return to Home</a></p>"
                + "</div>";
        resp.getWriter().write(HtmlUtil.page(req, "Forbidden", user, body));
    }
}
