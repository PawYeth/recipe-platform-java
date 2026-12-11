package com.recipeplatform.servlet;

import com.recipeplatform.dao.ActivityDao;
import com.recipeplatform.dao.RecipeDao;
import com.recipeplatform.dao.RecipeDaoImpl;
import com.recipeplatform.model.User;
import com.recipeplatform.util.HtmlUtil;
import com.recipeplatform.util.TransactionUtil;
import com.recipeplatform.util.UploadUtil;
import java.io.IOException;
import java.sql.SQLException;
import javax.servlet.ServletException;
import javax.servlet.annotation.MultipartConfig;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;
import javax.servlet.http.Part;

/**
 * Add a recipe: GET /recipes/add shows the form (with optional image upload),
 * POST validates and saves the recipe + photo path as PENDING. Login required (AuthFilter).
 */
@MultipartConfig(
        fileSizeThreshold = 524288,
        maxFileSize = UploadUtil.MAX_IMAGE_BYTES,
        maxRequestSize = 3L * 1024L * 1024L
)
public class AddRecipeServlet extends BaseServlet {

    private static final int MAX_TITLE = 120;

    private final RecipeDao recipeDao = new RecipeDaoImpl();
    private final ActivityDao activityDao = new ActivityDao();

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        render(req, resp, "Add Recipe", form(req, "", "", "", null));
    }

    @Override
    protected void doPost(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        req.setCharacterEncoding("UTF-8");
        User user = currentUser(req);
        String title = "";
        String ingredients = "";
        String instructions = "";
        Part photoPart;

        try {
            // Read multipart part first so container size-limit failures raise IllegalStateException
            // rather than Jetty wrapping getParameter() into a 400 BadMessageException.
            photoPart = req.getPart("photo");
            title = value(req, "title");
            ingredients = value(req, "ingredients");
            instructions = value(req, "instructions");
        } catch (IllegalStateException e) {
            render(req, resp, "Add Recipe", form(req, title, ingredients, instructions,
                    "Image must be 2 MB or smaller."));
            return;
        }

        String error = null;
        if (title.isEmpty()) {
            error = "Please enter a title.";
        } else if (title.length() > MAX_TITLE) {
            error = "The title must be at most " + MAX_TITLE + " characters.";
        } else if (ingredients.isEmpty()) {
            error = "Please list at least one ingredient.";
        } else if (instructions.isEmpty()) {
            error = "Please write the instructions.";
        }
        if (error != null) {
            render(req, resp, "Add Recipe", form(req, title, ingredients, instructions, error));
            return;
        }

        String photoPath = null;
        try {
            photoPath = UploadUtil.saveRecipeImage(photoPart);
        } catch (UploadUtil.ImageValidationException e) {
            render(req, resp, "Add Recipe", form(req, title, ingredients, instructions, e.getMessage()));
            return;
        } catch (IOException e) {
            log("Could not store uploaded recipe image", e);
            render(req, resp, "Add Recipe", form(req, title, ingredients, instructions,
                    "Could not save the uploaded image. Please try again."));
            return;
        }

        final String finalTitle = title;
        final String finalIngredients = ingredients;
        final String finalInstructions = instructions;
        final String savedPhotoPath = photoPath;
        try {
            TransactionUtil.run(c -> {
                int id = recipeDao.create(c, finalTitle, finalIngredients, finalInstructions,
                        savedPhotoPath, user.getId());
                activityDao.log(c, user.getId(), "RECIPE_SUBMITTED", "Recipe #" + id + ": " + finalTitle);
            });
            redirect(resp, "/dashboard", "msg", "Recipe submitted! It is pending approval.");
        } catch (SQLException | RuntimeException e) {
            UploadUtil.deleteQuietly(savedPhotoPath);
            log("Could not save recipe", e);
            render(req, resp, "Add Recipe", form(req, finalTitle, finalIngredients, finalInstructions,
                    "Could not save the recipe. Please try again."));
        }
    }

    private static String value(HttpServletRequest req, String name) {
        String v = req.getParameter(name);
        return v == null ? "" : v.trim();
    }

    private String form(HttpServletRequest req, String title, String ingredients, String instructions, String error) {
        StringBuilder sb = new StringBuilder();
        sb.append("<div class=\"form-card wide\"><h1>Add a recipe</h1>");
        sb.append("<p class=\"muted\">New recipes are reviewed before they appear in Discover.</p>");
        if (error != null) {
            sb.append(HtmlUtil.alert("error", error));
        }
        sb.append("<form method=\"post\" action=\"/recipes/add\" enctype=\"multipart/form-data\">");
        sb.append(HtmlUtil.csrfField(req));
        sb.append("<label for=\"title\">Title</label>");
        sb.append("<input type=\"text\" id=\"title\" name=\"title\" maxlength=\"").append(MAX_TITLE)
                .append("\" required value=\"").append(HtmlUtil.esc(title)).append("\">");
        sb.append("<label for=\"photo\">Recipe Photo (optional, JPG/PNG/WebP, max 2 MB)</label>");
        sb.append("<input type=\"file\" id=\"photo\" name=\"photo\" accept=\"image/jpeg,image/png,image/webp\">");
        sb.append("<label for=\"ingredients\">Ingredients (one per line)</label>");
        sb.append("<textarea id=\"ingredients\" name=\"ingredients\" rows=\"6\" required>")
                .append(HtmlUtil.esc(ingredients)).append("</textarea>");
        sb.append("<label for=\"instructions\">Instructions</label>");
        sb.append("<textarea id=\"instructions\" name=\"instructions\" rows=\"8\" required>")
                .append(HtmlUtil.esc(instructions)).append("</textarea>");
        sb.append("<button class=\"btn btn-primary\" type=\"submit\">Submit Recipe</button>");
        sb.append(" <a class=\"btn btn-outline-dark\" href=\"/dashboard\">Cancel</a>");
        sb.append("</form></div>");
        return sb.toString();
    }
}
