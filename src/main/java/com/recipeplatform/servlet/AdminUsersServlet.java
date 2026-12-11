package com.recipeplatform.servlet;

import com.recipeplatform.dao.UserDao;
import com.recipeplatform.dao.UserDaoImpl;
import com.recipeplatform.model.User;
import com.recipeplatform.util.HtmlUtil;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Read-only list of registered users and their roles: GET /admin/users.
 * Protected by AdminFilter.
 */
public class AdminUsersServlet extends BaseServlet {

    private final UserDao userDao = new UserDaoImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User admin = currentUser(req);
        if (admin == null || !admin.isAdmin()) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        StringBuilder body = new StringBuilder();
        body.append("<section class=\"banner\"><h1>Registered Users</h1>");
        body.append("<span class=\"role-pill\">ADMIN</span></section>");

        body.append("<div class=\"actions admin-actions\">");
        body.append("<a class=\"btn btn-outline-dark\" href=\"/admin\">&larr; Back to Moderation</a>");
        body.append("</div>");

        try {
            List<User> users = userDao.findAll();
            if (users.isEmpty()) {
                body.append("<p class=\"empty\">No users found.</p>");
            } else {
                body.append("<div class=\"table-wrap\"><table><thead><tr>");
                body.append("<th>ID</th><th>Name</th><th>Email</th><th>Role</th><th>Joined</th>");
                body.append("</tr></thead><tbody>");
                for (User u : users) {
                    String roleClass = u.isAdmin() ? "badge-admin" : "badge-user";
                    body.append("<tr>");
                    body.append("<td>").append(u.getId()).append("</td>");
                    body.append("<td>").append(HtmlUtil.esc(u.getName())).append("</td>");
                    body.append("<td>").append(HtmlUtil.esc(u.getEmail())).append("</td>");
                    body.append("<td><span class=\"badge ").append(roleClass).append("\">")
                            .append(HtmlUtil.esc(u.getRole())).append("</span></td>");
                    body.append("<td>").append(HtmlUtil.esc(HtmlUtil.shortDate(u.getCreatedAt()))).append("</td>");
                    body.append("</tr>");
                }
                body.append("</tbody></table></div>");
            }
        } catch (SQLException e) {
            log("Could not load users", e);
            body.append(HtmlUtil.alert("error", "Could not load users. Please try again."));
        }

        render(req, resp, "Users - Admin", body.toString());
    }
}
