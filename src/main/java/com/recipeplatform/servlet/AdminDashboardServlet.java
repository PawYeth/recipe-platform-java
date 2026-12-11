package com.recipeplatform.servlet;

import com.recipeplatform.dao.RecipeDao;
import com.recipeplatform.dao.RecipeDaoImpl;
import com.recipeplatform.dao.UserDao;
import com.recipeplatform.dao.UserDaoImpl;
import com.recipeplatform.model.Recipe;
import com.recipeplatform.model.User;
import com.recipeplatform.util.HtmlUtil;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import java.util.Map;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Admin moderation dashboard: GET /admin shows recipe status counts, total users,
 * and a table of PENDING recipes with Approve/Reject actions. Protected by AdminFilter.
 */
public class AdminDashboardServlet extends BaseServlet {

    private final RecipeDao recipeDao = new RecipeDaoImpl();
    private final UserDao userDao = new UserDaoImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User admin = currentUser(req);
        if (admin == null || !admin.isAdmin()) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        StringBuilder body = new StringBuilder();
        body.append("<section class=\"banner\"><h1>Admin Moderation</h1>");
        body.append("<span class=\"role-pill\">ADMIN</span></section>");

        try {
            Map<String, Integer> counts = recipeDao.countByStatus();
            int pendingCount = counts.getOrDefault("PENDING", 0);
            int approvedCount = counts.getOrDefault("APPROVED", 0);
            int rejectedCount = counts.getOrDefault("REJECTED", 0);
            int totalUsers = userDao.count();

            body.append("<div class=\"stats stats-4\">");
            body.append(stat(pendingCount, "Pending", "stat-yellow"));
            body.append(stat(approvedCount, "Approved", "stat-green"));
            body.append(stat(rejectedCount, "Rejected", "stat-red"));
            body.append(stat(totalUsers, "Total Users", "stat-orange"));
            body.append("</div>");

            body.append("<div class=\"actions\">");
            body.append("<a class=\"btn btn-primary\" href=\"/admin/users\">View Users</a>");
            body.append("<a class=\"btn btn-outline-dark\" href=\"/recipes\">Discover Recipes</a>");
            body.append("</div>");

            body.append("<h2>Pending Recipes</h2>");
            List<Recipe> pending = recipeDao.findByStatus("PENDING");
            if (pending.isEmpty()) {
                body.append("<p class=\"empty\">No pending recipes to review.</p>");
            } else {
                body.append("<div class=\"table-wrap\"><table><thead><tr>");
                body.append("<th>Title</th><th>Author</th><th>Submitted</th><th>Actions</th>");
                body.append("</tr></thead><tbody>");
                for (Recipe r : pending) {
                    body.append("<tr>");
                    body.append("<td><a href=\"/recipe?id=").append(r.getId()).append("\">")
                            .append(HtmlUtil.esc(r.getTitle())).append("</a></td>");
                    body.append("<td>").append(HtmlUtil.esc(r.getAuthorName())).append("</td>");
                    body.append("<td>").append(HtmlUtil.esc(HtmlUtil.shortDate(r.getCreatedAt()))).append("</td>");
                    body.append("<td class=\"table-actions\">");
                    body.append(actionForm(req, r.getId(), "approve", "Approve", "btn-approve"));
                    body.append(actionForm(req, r.getId(), "reject", "Reject", "btn-reject"));
                    body.append("</td>");
                    body.append("</tr>");
                }
                body.append("</tbody></table></div>");
            }
        } catch (SQLException e) {
            log("Could not load admin dashboard", e);
            body.append(HtmlUtil.alert("error", "Could not load moderation queue. Please try again."));
        }

        render(req, resp, "Admin Moderation", body.toString());
    }

    private static String stat(int number, String label, String cssClass) {
        return "<div class=\"stat " + cssClass + "\"><div class=\"stat-number\">" + number
                + "</div><div>" + label + "</div></div>";
    }

    private static String actionForm(HttpServletRequest req, int recipeId, String action,
                                     String label, String btnClass) {
        return "<form class=\"inline-form\" method=\"post\" action=\"/admin/recipes/action\">"
                + HtmlUtil.csrfField(req)
                + "<input type=\"hidden\" name=\"id\" value=\"" + recipeId + "\">"
                + "<input type=\"hidden\" name=\"action\" value=\"" + action + "\">"
                + "<button class=\"btn btn-sm " + btnClass + "\" type=\"submit\">" + label + "</button>"
                + "</form>";
    }
}
