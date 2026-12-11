package com.recipeplatform.servlet;

import com.recipeplatform.dao.CommentDao;
import com.recipeplatform.dao.CommentDaoImpl;
import com.recipeplatform.dao.RatingDao;
import com.recipeplatform.dao.RatingDaoImpl;
import com.recipeplatform.dao.RecipeDao;
import com.recipeplatform.dao.RecipeDaoImpl;
import com.recipeplatform.model.Comment;
import com.recipeplatform.model.Rating;
import com.recipeplatform.model.Recipe;
import com.recipeplatform.model.User;
import com.recipeplatform.util.HtmlUtil;
import com.recipeplatform.util.UploadUtil;
import java.io.IOException;
import java.sql.SQLException;
import java.util.List;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * One recipe: GET /recipe?id=5
 * Approved recipes are public. Pending or rejected ones are visible only to their owner and admins.
 */
public class RecipeDetailServlet extends BaseServlet {

    private final RecipeDao recipeDao = new RecipeDaoImpl();
    private final RatingDao ratingDao = new RatingDaoImpl();
    private final CommentDao commentDao = new CommentDaoImpl();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        int id;
        try {
            id = Integer.parseInt(req.getParameter("id"));
        } catch (NumberFormatException e) {
            notFound(req, resp);
            return;
        }

        try {
            Recipe recipe = recipeDao.findById(id);
            User user = currentUser(req);

            boolean visible = recipe != null && ("APPROVED".equals(recipe.getStatus())
                    || (user != null && (user.isAdmin() || user.getId() == recipe.getUserId())));
            if (!visible) {
                notFound(req, resp);
                return;
            }
            Rating userRating = (user != null) ? ratingDao.findByRecipeAndUser(id, user.getId()) : null;
            List<Comment> comments = commentDao.findByRecipe(id);
            render(req, resp, recipe.getTitle(), detailHtml(req, recipe, user, userRating, comments));
        } catch (SQLException e) {
            log("Could not load recipe", e);
            render(req, resp, "Error", HtmlUtil.alert("error", "Could not load this recipe. Please try again."));
        }
    }

    private String detailHtml(HttpServletRequest req, Recipe r, User user, Rating userRating, List<Comment> comments) {
        StringBuilder sb = new StringBuilder();
        sb.append("<article class=\"detail\">");
        sb.append("<a class=\"muted\" href=\"/recipes\">&larr; Back to recipes</a>");
        sb.append("<h1>").append(HtmlUtil.esc(r.getTitle())).append("</h1>");
        sb.append("<p class=\"muted\">by ").append(HtmlUtil.esc(r.getAuthorName()))
                .append(" &middot; ").append(HtmlUtil.esc(HtmlUtil.shortDate(r.getCreatedAt())))
                .append(" &middot; ").append(HtmlUtil.badge(r.getStatus())).append("</p>");
        sb.append("<p class=\"rating\">").append(HtmlUtil.stars(r.getAvgRating(), r.getRatingCount())).append("</p>");
        if (UploadUtil.isSafeFilename(r.getPhotoPath())) {
            sb.append("<div class=\"detail-img\">");
            sb.append("<img src=\"/uploads/").append(HtmlUtil.esc(r.getPhotoPath()))
                    .append("\" alt=\"").append(HtmlUtil.esc(r.getTitle())).append("\">");
            sb.append("</div>");
        } else {
            sb.append("<div class=\"detail-img detail-img-placeholder\" aria-hidden=\"true\">&#127859;</div>");
        }
        sb.append(ratingSectionHtml(req, r, user, userRating));

        sb.append("<h2>Ingredients</h2><ul class=\"ingredients\">");
        for (String line : r.getIngredients().split("\\R")) {
            if (!line.isBlank()) {
                sb.append("<li>").append(HtmlUtil.esc(line.trim())).append("</li>");
            }
        }
        sb.append("</ul>");

        sb.append("<h2>Instructions</h2>");
        sb.append("<p class=\"instructions\">").append(HtmlUtil.esc(r.getInstructions())).append("</p>");
        sb.append(commentsSectionHtml(req, r, user, comments));
        sb.append("</article>");
        return sb.toString();
    }

    private String ratingSectionHtml(HttpServletRequest req, Recipe r, User user, Rating userRating) {
        if (!"APPROVED".equals(r.getStatus())) {
            return "<p class=\"muted\">Only approved recipes can be rated.</p>";
        }
        if (user == null) {
            return "<p class=\"muted\"><a href=\"/login\">Log in to rate</a> this recipe.</p>";
        }
        if (user.getId() == r.getUserId()) {
            return "<p class=\"muted\">You cannot rate your own recipe.</p>";
        }

        StringBuilder sb = new StringBuilder();
        sb.append("<form class=\"rating-form\" method=\"post\" action=\"/recipes/rate\">");
        sb.append(HtmlUtil.csrfField(req));
        sb.append("<input type=\"hidden\" name=\"recipeId\" value=\"").append(r.getId()).append("\">");
        for (int star = 1; star <= 5; star++) {
            boolean checked = userRating != null && userRating.getStars() == star;
            sb.append("<label class=\"star-option\">");
            sb.append("<input type=\"radio\" name=\"stars\" value=\"").append(star).append("\"");
            if (checked) {
                sb.append(" checked");
            }
            sb.append(" required> ").append(star).append(" &#9733;</label>");
        }
        String buttonLabel = userRating != null ? "Update Rating" : "Submit Rating";
        sb.append("<button class=\"btn btn-primary btn-sm\" type=\"submit\">").append(buttonLabel).append("</button>");
        if (userRating != null) {
            sb.append("<span class=\"muted\">Your rating: ").append(userRating.getStars()).append(" &#9733;</span>");
        }
        sb.append("</form>");
        return sb.toString();
    }

    private String commentsSectionHtml(HttpServletRequest req, Recipe r, User user, List<Comment> comments) {
        StringBuilder sb = new StringBuilder();
        sb.append("<section class=\"comments-section\">");
        sb.append("<h2>Comments (").append(comments.size()).append(")</h2>");

        if (user != null) {
            sb.append("<form class=\"comment-form\" method=\"post\" action=\"/recipes/comment\">");
            sb.append(HtmlUtil.csrfField(req));
            sb.append("<input type=\"hidden\" name=\"recipeId\" value=\"").append(r.getId()).append("\">");
            sb.append("<label for=\"comment-content\">Add a comment</label>");
            sb.append("<textarea id=\"comment-content\" name=\"content\" rows=\"3\" maxlength=\"1000\" required "
                    + "placeholder=\"Share your thoughts (max 1000 characters)...\"></textarea>");
            sb.append("<button class=\"btn btn-primary btn-sm\" type=\"submit\">Post Comment</button>");
            sb.append("</form>");
        } else {
            sb.append("<p class=\"muted\"><a href=\"/login\">Log in to comment</a> on this recipe.</p>");
        }

        if (comments.isEmpty()) {
            sb.append("<p class=\"muted\">No comments yet.</p>");
        } else {
            sb.append("<div class=\"comment-list\">");
            for (Comment c : comments) {
                sb.append("<div class=\"comment-item\">");
                sb.append("<div class=\"comment-header\">");
                sb.append("<span><strong>").append(HtmlUtil.esc(c.getAuthorName())).append("</strong> ")
                        .append("<span class=\"muted\">&middot; ")
                        .append(HtmlUtil.esc(HtmlUtil.shortDate(c.getCreatedAt())))
                        .append("</span></span>");
                if (user != null && (user.isAdmin() || user.getId() == c.getUserId())) {
                    sb.append("<form class=\"inline-form\" method=\"post\" action=\"/recipes/comment/delete\">");
                    sb.append(HtmlUtil.csrfField(req));
                    sb.append("<input type=\"hidden\" name=\"commentId\" value=\"").append(c.getId()).append("\">");
                    sb.append("<button class=\"btn btn-reject btn-sm\" type=\"submit\">Delete</button>");
                    sb.append("</form>");
                }
                sb.append("</div>");
                sb.append("<p class=\"comment-body\">").append(HtmlUtil.esc(c.getContent())).append("</p>");
                sb.append("</div>");
            }
            sb.append("</div>");
        }
        sb.append("</section>");
        return sb.toString();
    }

    private void notFound(HttpServletRequest req, HttpServletResponse resp) throws IOException {
        resp.setStatus(HttpServletResponse.SC_NOT_FOUND);
        render(req, resp, "Not found",
                "<div class=\"empty\"><h1>Recipe not found</h1><p><a href=\"/recipes\">Back to recipes</a></p></div>");
    }
}
