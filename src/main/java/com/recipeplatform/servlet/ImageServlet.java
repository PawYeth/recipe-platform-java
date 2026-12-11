package com.recipeplatform.servlet;

import com.recipeplatform.util.UploadUtil;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.servlet.ServletException;
import javax.servlet.http.HttpServlet;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpServletResponse;

/**
 * Streams uploaded recipe images from the external upload directory ({@link UploadUtil#getUploadDir()})
 * at {@code /uploads/*}. Rejects path traversal attempts and returns 404 for missing or invalid files.
 */
public class ImageServlet extends HttpServlet {

    @Override
    protected void doGet(HttpServletRequest req, HttpServletResponse resp) throws ServletException, IOException {
        String requestUri = req.getRequestURI();
        if (requestUri != null && (requestUri.contains("..") || requestUri.contains("\\"))) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid image path.");
            return;
        }

        String pathInfo = req.getPathInfo();
        if (pathInfo == null || pathInfo.isEmpty() || "/".equals(pathInfo)) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        String filename = pathInfo.substring(1);
        if (filename.contains("/") || filename.contains("\\") || filename.contains("..")
                || filename.indexOf('\0') >= 0) {
            resp.sendError(HttpServletResponse.SC_BAD_REQUEST, "Invalid image path.");
            return;
        }

        Path file = UploadUtil.resolveExistingSafePath(filename);
        String contentType = UploadUtil.contentTypeForFilename(filename);
        if (file == null || contentType == null || !Files.isRegularFile(file) || !Files.isReadable(file)) {
            resp.sendError(HttpServletResponse.SC_NOT_FOUND);
            return;
        }

        resp.setContentType(contentType);
        resp.setHeader("X-Content-Type-Options", "nosniff");
        resp.setHeader("Cache-Control", "public, max-age=86400");
        resp.setContentLengthLong(Files.size(file));

        try (InputStream in = Files.newInputStream(file);
             OutputStream out = resp.getOutputStream()) {
            in.transferTo(out);
        }
    }
}
