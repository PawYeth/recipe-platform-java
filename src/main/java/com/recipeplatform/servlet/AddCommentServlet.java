package com.recipeplatform.servlet;

import com.recipeplatform.dao.ActivityDao;
import com.recipeplatform.dao.CommentDao;
import com.recipeplatform.dao.CommentDaoImpl;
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
 * Handles new comment submissions: POST /recipes/comment.
 * Validates non-blank content (max 1000 chars), creates the comment, and logs COMMENT_ADDED
 * in a single transaction.
 */
public class AddCommentServlet extends BaseServlet {

    private static final int MAX_COMMENT_LENGTH = 1000;

    private final RecipeDao recipeDao = new RecipeDaoImpl();
    private final CommentDao commentDao = new CommentDaoImpl();
    private final ActivityDao activityDao = new ActivityDao();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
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

        String rawContent = req.getParameter("content");
        String content = rawContent == null ? "" : rawContent.trim();
        if (content.isEmpty()) {
            redirect(resp, "/recipe?id=" + recipeId, "err", "Comment cannot be blank.");
            return;
        }
        if (content.length() > MAX_COMMENT_LENGTH) {
            redirect(resp, "/recipe?id=" + recipeId, "err",
                    "Comment must be at most " + MAX_COMMENT_LENGTH + " characters.");
            return;
        }

        try {
            Recipe recipe = recipeDao.findById(recipeId);
            boolean visible = recipe != null && ("APPROVED".equals(recipe.getStatus())
                    || user.isAdmin() || user.getId() == recipe.getUserId());
            if (!visible) {
                redirect(resp, "/recipes", "err", "Recipe not found.");
                return;
            }

            TransactionUtil.run(c -> {
                int commentId = commentDao.create(c, recipeId, user.getId(), content);
                activityDao.log(c, user.getId(), "COMMENT_ADDED",
                        "Comment #" + commentId + " on recipe #" + recipeId);
            });
            redirect(resp, "/recipe?id=" + recipeId, "msg", "Comment added!");
        } catch (SQLException e) {
            log("Could not save comment for recipe #" + recipeId, e);
            redirect(resp, "/recipe?id=" + recipeId, "err", "Could not post your comment. Please try again.");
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
