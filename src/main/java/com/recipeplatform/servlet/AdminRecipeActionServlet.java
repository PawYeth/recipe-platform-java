package com.recipeplatform.servlet;

import com.recipeplatform.dao.ActivityDao;
import com.recipeplatform.dao.RecipeDao;
import com.recipeplatform.dao.RecipeDaoImpl;
import com.recipeplatform.model.User;
import com.recipeplatform.util.TransactionUtil;
import java.io.IOException;
import java.sql.SQLException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Handles admin recipe moderation actions: POST /admin/recipes/action
 * updates the recipe status and logs the activity in a single transaction.
 */
public class AdminRecipeActionServlet extends BaseServlet {

    private final RecipeDao recipeDao = new RecipeDaoImpl();
    private final ActivityDao activityDao = new ActivityDao();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User admin = currentUser(req);
        if (admin == null || !admin.isAdmin()) {
            resp.sendError(HttpServletResponse.SC_FORBIDDEN);
            return;
        }

        int recipeId;
        try {
            recipeId = Integer.parseInt(req.getParameter("id"));
            if (recipeId <= 0) {
                redirect(resp, "/admin", "err", "Invalid recipe id.");
                return;
            }
        } catch (NumberFormatException e) {
            redirect(resp, "/admin", "err", "Invalid recipe id.");
            return;
        }

        String action = req.getParameter("action");
        String newStatus;
        String activityAction;
        String successMessage;

        if ("approve".equals(action)) {
            newStatus = "APPROVED";
            activityAction = "RECIPE_APPROVED";
            successMessage = "Recipe #" + recipeId + " approved.";
        } else if ("reject".equals(action)) {
            newStatus = "REJECTED";
            activityAction = "RECIPE_REJECTED";
            successMessage = "Recipe #" + recipeId + " rejected.";
        } else {
            redirect(resp, "/admin", "err", "Invalid moderation action.");
            return;
        }

        try {
            boolean updated = TransactionUtil.execute(c -> {
                int rows = recipeDao.updateStatus(recipeId, newStatus, c);
                if (rows == 0) {
                    return false;
                }
                activityDao.log(c, admin.getId(), activityAction,
                        "Recipe #" + recipeId + " moderated by admin #" + admin.getId());
                return true;
            });

            if (!updated) {
                redirect(resp, "/admin", "err", "Recipe not found.");
                return;
            }
            redirect(resp, "/admin", "msg", successMessage);
        } catch (SQLException e) {
            log("Could not moderate recipe #" + recipeId, e);
            redirect(resp, "/admin", "err", "Could not update recipe status. Please try again.");
        }
    }
}
