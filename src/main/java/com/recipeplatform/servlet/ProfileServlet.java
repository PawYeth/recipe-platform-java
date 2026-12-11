package com.recipeplatform.servlet;

import com.recipeplatform.dao.ActivityDao;
import com.recipeplatform.dao.UserDao;
import com.recipeplatform.dao.UserDaoImpl;
import com.recipeplatform.model.User;
import com.recipeplatform.util.HtmlUtil;
import com.recipeplatform.util.PasswordUtil;
import com.recipeplatform.util.TransactionUtil;
import java.io.IOException;
import java.sql.SQLException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.HttpSession;

/**
 * Profile management: GET /profile shows user details and forms to update display name
 * or password; POST /profile validates, persists, refreshes session User, logs activity,
 * and redirects via Post/Redirect/Get. Protected by AuthFilter.
 */
public class ProfileServlet extends BaseServlet {

    private static final int MAX_NAME_LENGTH = 100;
    private static final int MIN_PASSWORD_LENGTH = 6;

    private final UserDao userDao = new UserDaoImpl();
    private final ActivityDao activityDao = new ActivityDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User sessionUser = currentUser(req);
        if (sessionUser == null) {
            redirect(resp, "/login", "err", "Please log in first.");
            return;
        }

        User user = sessionUser;
        try {
            User fresh = userDao.findById(sessionUser.getId());
            if (fresh != null) {
                user = fresh;
                refreshSessionUser(req, fresh);
            }
        } catch (SQLException e) {
            log("Could not refresh profile for user #" + sessionUser.getId(), e);
        }

        render(req, resp, "My Profile", profileHtml(req, user));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        User sessionUser = currentUser(req);
        if (sessionUser == null) {
            redirect(resp, "/login", "err", "Please log in first.");
            return;
        }

        String action = req.getParameter("action");
        if ("update-name".equals(action)) {
            handleUpdateName(req, resp, sessionUser);
        } else if ("change-password".equals(action)) {
            handleChangePassword(req, resp, sessionUser);
        } else {
            redirect(resp, "/profile", "err", "Invalid profile action.");
        }
    }

    private void handleUpdateName(HttpServletRequest req, HttpServletResponse resp, User sessionUser)
            throws IOException {
        String rawName = req.getParameter("name");
        String name = rawName == null ? "" : rawName.trim();
        if (name.isEmpty()) {
            redirect(resp, "/profile", "err", "Display name cannot be empty.");
            return;
        }
        if (name.length() > MAX_NAME_LENGTH) {
            redirect(resp, "/profile", "err", "Display name must be at most " + MAX_NAME_LENGTH + " characters.");
            return;
        }

        try {
            boolean updated = TransactionUtil.execute(c -> {
                int rows = userDao.updateName(c, sessionUser.getId(), name);
                if (rows == 0) {
                    return false;
                }
                activityDao.log(c, sessionUser.getId(), "PROFILE_UPDATED", "Updated display name to " + name);
                return true;
            });

            if (!updated) {
                redirect(resp, "/profile", "err", "Account could not be found.");
                return;
            }

            User refreshed = userDao.findById(sessionUser.getId());
            if (refreshed != null) {
                refreshSessionUser(req, refreshed);
            }
            redirect(resp, "/profile", "msg", "Display name updated.");
        } catch (SQLException e) {
            log("Could not update profile name for user #" + sessionUser.getId(), e);
            redirect(resp, "/profile", "err", "Could not update your display name. Please try again.");
        }
    }

    private void handleChangePassword(HttpServletRequest req, HttpServletResponse resp, User sessionUser)
            throws IOException {
        String currentPassword = valueOrEmpty(req.getParameter("currentPassword"));
        String newPassword = valueOrEmpty(req.getParameter("newPassword"));
        String confirmPassword = valueOrEmpty(req.getParameter("confirmPassword"));

        if (currentPassword.isEmpty()) {
            redirect(resp, "/profile", "err", "Please enter your current password.");
            return;
        }
        if (newPassword.length() < MIN_PASSWORD_LENGTH) {
            redirect(resp, "/profile", "err",
                    "New password must be at least " + MIN_PASSWORD_LENGTH + " characters long.");
            return;
        }
        if (!newPassword.equals(confirmPassword)) {
            redirect(resp, "/profile", "err", "The two new passwords do not match.");
            return;
        }

        try {
            User dbUser = userDao.findById(sessionUser.getId());
            if (dbUser == null) {
                redirect(resp, "/profile", "err", "Account could not be found.");
                return;
            }
            if (!PasswordUtil.verify(currentPassword, dbUser.getPasswordHash())) {
                redirect(resp, "/profile", "err", "Current password is incorrect.");
                return;
            }

            String newHash = PasswordUtil.hash(newPassword);
            TransactionUtil.run(c -> {
                userDao.updatePasswordHash(c, sessionUser.getId(), newHash);
                activityDao.log(c, sessionUser.getId(), "PASSWORD_CHANGED", "Password changed");
            });

            User refreshed = userDao.findById(sessionUser.getId());
            if (refreshed != null) {
                refreshSessionUser(req, refreshed);
            }
            redirect(resp, "/profile", "msg", "Password changed successfully.");
        } catch (SQLException e) {
            log("Could not change password for user #" + sessionUser.getId(), e);
            redirect(resp, "/profile", "err", "Could not update your password. Please try again.");
        }
    }

    private void refreshSessionUser(HttpServletRequest req, User user) {
        HttpSession session = req.getSession(false);
        if (session != null) {
            session.setAttribute(SESSION_USER, user);
        }
    }

    private static String valueOrEmpty(String value) {
        return value == null ? "" : value;
    }

    private String profileHtml(HttpServletRequest req, User user) {
        String roleClass = user.isAdmin() ? "badge-admin" : "badge-user";
        String joinDate = HtmlUtil.shortDate(user.getCreatedAt());

        StringBuilder sb = new StringBuilder();
        sb.append("<section class=\"banner\"><h1>My Profile</h1>");
        sb.append("<span class=\"role-pill\">").append(HtmlUtil.esc(user.getRole())).append("</span></section>");

        sb.append("<div class=\"profile-grid\">");

        // Account summary card
        sb.append("<section class=\"profile-card\">");
        sb.append("<h2>Account Details</h2>");
        sb.append("<dl class=\"profile-meta\">");
        sb.append("<dt>Name</dt><dd>").append(HtmlUtil.esc(user.getName())).append("</dd>");
        sb.append("<dt>Email</dt><dd>").append(HtmlUtil.esc(user.getEmail()))
                .append(" <span class=\"muted\">(read-only)</span></dd>");
        sb.append("<dt>Role</dt><dd><span class=\"badge ").append(roleClass).append("\">")
                .append(HtmlUtil.esc(user.getRole())).append("</span></dd>");
        sb.append("<dt>Joined</dt><dd>").append(HtmlUtil.esc(joinDate)).append("</dd>");
        sb.append("</dl>");
        sb.append("</section>");

        // Form (a): Change Display Name
        sb.append("<section class=\"profile-card\">");
        sb.append("<h2 id=\"change-name-heading\">Update Display Name</h2>");
        sb.append("<form method=\"post\" action=\"/profile\" aria-labelledby=\"change-name-heading\">");
        sb.append(HtmlUtil.csrfField(req));
        sb.append("<input type=\"hidden\" name=\"action\" value=\"update-name\">");
        sb.append("<label for=\"profile-email\">Email (read-only)</label>");
        sb.append("<input type=\"email\" id=\"profile-email\" value=\"")
                .append(HtmlUtil.esc(user.getEmail())).append("\" readonly>");
        sb.append("<label for=\"profile-name\">Display Name</label>");
        sb.append("<input type=\"text\" id=\"profile-name\" name=\"name\" maxlength=\"")
                .append(MAX_NAME_LENGTH).append("\" autocomplete=\"name\" required value=\"")
                .append(HtmlUtil.esc(user.getName())).append("\">");
        sb.append("<button class=\"btn btn-primary\" type=\"submit\">Save Name</button>");
        sb.append("</form>");
        sb.append("</section>");

        // Form (b): Change Password
        sb.append("<section class=\"profile-card\">");
        sb.append("<h2 id=\"change-password-heading\">Change Password</h2>");
        sb.append("<form method=\"post\" action=\"/profile\" aria-labelledby=\"change-password-heading\">");
        sb.append(HtmlUtil.csrfField(req));
        sb.append("<input type=\"hidden\" name=\"action\" value=\"change-password\">");
        sb.append("<label for=\"currentPassword\">Current Password</label>");
        sb.append("<input type=\"password\" id=\"currentPassword\" name=\"currentPassword\" "
                + "autocomplete=\"current-password\" required>");
        sb.append("<label for=\"newPassword\">New Password (at least ")
                .append(MIN_PASSWORD_LENGTH).append(" characters)</label>");
        sb.append("<input type=\"password\" id=\"newPassword\" name=\"newPassword\" minlength=\"")
                .append(MIN_PASSWORD_LENGTH).append("\" autocomplete=\"new-password\" required>");
        sb.append("<label for=\"confirmPassword\">Confirm New Password</label>");
        sb.append("<input type=\"password\" id=\"confirmPassword\" name=\"confirmPassword\" minlength=\"")
                .append(MIN_PASSWORD_LENGTH).append("\" autocomplete=\"new-password\" required>");
        sb.append("<button class=\"btn btn-primary\" type=\"submit\">Change Password</button>");
        sb.append("</form>");
        sb.append("</section>");

        sb.append("</div>");
        return sb.toString();
    }
}
