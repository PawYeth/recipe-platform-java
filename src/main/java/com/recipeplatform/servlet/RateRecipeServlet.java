package com.recipeplatform.servlet;

import com.recipeplatform.dao.ActivityDao;
import com.recipeplatform.dao.RatingDao;
import com.recipeplatform.dao.RatingDaoImpl;
import com.recipeplatform.dao.RecipeDao;
import com.recipeplatform.dao.RecipeDaoImpl;
import com.recipeplatform.model.Recipe;
import com.recipeplatform.model.User;
import com.recipeplatform.util.TransactionUtil;
import java.io.IOException;
import java.sql.SQLException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Handles star rating submissions: POST /recipes/rate.
 * Validates stars (1-5), recipe approval, and non-owner constraint, then upserts rating
 * and logs RECIPE_RATED in a single transaction.
 */
public class RateRecipeServlet extends BaseServlet {

    private final RecipeDao recipeDao = new RecipeDaoImpl();
    private final RatingDao ratingDao = new RatingDaoImpl();
    private final ActivityDao activityDao = new ActivityDao();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = currentUser(req);
        if (user == null) {
            redirect(resp, "/login", "err", "Please log in first.");
            return;
        }

        int recipeId = parsePositiveInt(req.getParameter("recipeId"));
        if (recipeId <= 0) {
            redirect(resp, "/recipes", "err", "Invalid recipe id.");
            return;
        }

        int stars = parsePositiveInt(req.getParameter("stars"));
        if (stars < 1 || stars > 5) {
            redirect(resp, "/recipe?id=" + recipeId, "err", "Please choose a rating between 1 and 5 stars.");
            return;
        }

        try {
            Recipe recipe = recipeDao.findById(recipeId);
            if (recipe == null) {
                redirect(resp, "/recipes", "err", "Recipe not found.");
                return;
            }
            if (!"APPROVED".equals(recipe.getStatus())) {
                redirect(resp, "/recipe?id=" + recipeId, "err", "Only approved recipes can be rated.");
                return;
            }
            if (recipe.getUserId() == user.getId()) {
                redirect(resp, "/recipe?id=" + recipeId, "err", "You cannot rate your own recipe.");
                return;
            }

            TransactionUtil.run(c -> {
                ratingDao.upsert(c, recipeId, user.getId(), stars);
                activityDao.log(c, user.getId(), "RECIPE_RATED",
                        "Recipe #" + recipeId + " rated " + stars + " stars");
            });
            redirect(resp, "/recipe?id=" + recipeId, "msg", "Rating saved!");
        } catch (SQLException e) {
            log("Could not save rating for recipe #" + recipeId, e);
            redirect(resp, "/recipe?id=" + recipeId, "err", "Could not save your rating. Please try again.");
        }
    }

    private static int parsePositiveInt(String raw) {
        if (raw == null) {
            return -1;
        }
        try {
            int val = Integer.parseInt(raw.trim());
            return val > 0 ? val : -1;
        } catch (NumberFormatException e) {
            return -1;
        }
    }
}
