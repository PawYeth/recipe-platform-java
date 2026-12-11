package com.recipeplatform.servlet;

import com.recipeplatform.dao.CommentDao;
import com.recipeplatform.dao.CommentDaoImpl;
import com.recipeplatform.model.Comment;
import com.recipeplatform.model.User;
import java.io.IOException;
import java.sql.SQLException;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Handles comment deletion: POST /recipes/comment/delete.
 * Only the comment's author or an ADMIN can delete it.
 */
public class DeleteCommentServlet extends BaseServlet {

    private final CommentDao commentDao = new CommentDaoImpl();

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        User user = currentUser(req);
        if (user == null) {
            redirect(resp, "/login", "err", "Please log in first.");
            return;
        }

        int commentId = parsePositiveInt(req.getParameter("commentId"));
        if (commentId <= 0) {
            redirect(resp, "/recipes", "err", "Invalid comment id.");
            return;
        }

        try {
            Comment comment = commentDao.findById(commentId);
            if (comment == null) {
                redirect(resp, "/recipes", "err", "Comment not found.");
                return;
            }
            if (!user.isAdmin() && comment.getUserId() != user.getId()) {
                resp.sendError(HttpServletResponse.SC_FORBIDDEN);
                return;
            }

            commentDao.delete(commentId);
            redirect(resp, "/recipe?id=" + comment.getRecipeId(), "msg", "Comment deleted.");
        } catch (SQLException e) {
            log("Could not delete comment #" + commentId, e);
            redirect(resp, "/recipes", "err", "Could not delete comment. Please try again.");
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
