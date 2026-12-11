package com.recipeplatform.util;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.UUID;
import java.util.regex.Pattern;
import javax.servlet.http.Part;

/**
 * Handles validation, safe UUID storage, and retrieval of uploaded recipe images.
 * Files are stored outside the webapp tree in the directory given by the
 * {@code recipe.upload.dir} system property (defaulting to {@code ./uploads}).
 */
public final class UploadUtil {

    /** System property used to override the default upload directory. */
    public static final String UPLOAD_DIR_PROPERTY = "recipe.upload.dir";

    /** Default upload directory relative to the server working directory. */
    public static final String DEFAULT_UPLOAD_DIR = "uploads";

    /** Maximum permitted image file size: 2 MB. */
    public static final long MAX_IMAGE_BYTES = 2L * 1024L * 1024L;

    private static final int MAGIC_HEADER_BYTES = 12;
    private static final Pattern SAFE_FILENAME = Pattern.compile("^[A-Za-z0-9_-]+\\.(jpg|jpeg|png|webp)$",
            Pattern.CASE_INSENSITIVE);

    private UploadUtil() {
    }

    /** Exception thrown when an uploaded file fails size, MIME type, or magic-byte validation. */
    public static final class ImageValidationException extends Exception {

        /**
         * Creates a validation exception with a user-facing error message.
         *
         * @param message description of the validation failure
         */
        public ImageValidationException(String message) {
            super(message);
        }
    }

    private enum ImageType {
        JPEG(".jpg", "image/jpeg"),
        PNG(".png", "image/png"),
        WEBP(".webp", "image/webp");

        final String extension;
        final String mimeType;

        ImageType(String extension, String mimeType) {
            this.extension = extension;
            this.mimeType = mimeType;
        }
    }

    /**
     * Returns the normalized absolute upload directory path from {@code recipe.upload.dir},
     * falling back to {@code ./uploads}.
     */
    public static Path getUploadDir() {
        String configured = System.getProperty(UPLOAD_DIR_PROPERTY);
        String raw = (configured == null || configured.isBlank()) ? DEFAULT_UPLOAD_DIR : configured.trim();
        return Paths.get(raw).toAbsolutePath().normalize();
    }

    /**
     * Validates an optional uploaded image {@link Part} (size, Content-Type, and magic bytes)
     * and saves it under a random UUID filename inside {@link #getUploadDir()}.
     *
     * @param part uploaded multipart field (may be {@code null} or empty)
     * @return generated UUID filename (e.g., {@code <uuid>.jpg}), or {@code null} if no file was selected
     * @throws ImageValidationException if the file is invalid (bad type, magic bytes, empty, or > 2 MB)
     * @throws IOException              if writing the file to disk fails
     */
    public static String saveRecipeImage(Part part) throws ImageValidationException, IOException {
        if (part == null) {
            return null;
        }

        String submittedName = part.getSubmittedFileName();
        long reportedSize = part.getSize();
        if (reportedSize == 0) {
            if (submittedName == null || submittedName.isBlank()) {
                return null;
            }
            throw new ImageValidationException("The uploaded image file is empty.");
        }
        if (reportedSize > MAX_IMAGE_BYTES) {
            throw new ImageValidationException("Image must be 2 MB or smaller.");
        }

        ImageType declaredType = parseAllowedMimeType(part.getContentType());
        if (declaredType == null) {
            throw new ImageValidationException("Only JPG, PNG, and WebP images are allowed.");
        }

        Path uploadDir = getUploadDir();
        Files.createDirectories(uploadDir);

        String generatedName = UUID.randomUUID().toString() + declaredType.extension;
        Path target = uploadDir.resolve(generatedName).normalize();
        if (!target.startsWith(uploadDir)) {
            throw new IOException("Invalid upload destination path.");
        }

        boolean saved = false;
        try (InputStream in = part.getInputStream()) {
            byte[] header = new byte[MAGIC_HEADER_BYTES];
            int headerLen = readUpTo(in, header);
            if (headerLen == 0) {
                throw new ImageValidationException("The uploaded image file is empty.");
            }
            if (!matchesMagicBytes(declaredType, header, headerLen)) {
                throw new ImageValidationException(
                        "File contents do not match an allowed JPG, PNG, or WebP image.");
            }

            try (OutputStream out = Files.newOutputStream(target)) {
                out.write(header, 0, headerLen);
                long totalBytes = headerLen;
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) != -1) {
                    totalBytes += read;
                    if (totalBytes > MAX_IMAGE_BYTES) {
                        throw new ImageValidationException("Image must be 2 MB or smaller.");
                    }
                    out.write(buffer, 0, read);
                }
            }
            saved = true;
            return generatedName;
        } finally {
            if (!saved) {
                Files.deleteIfExists(target);
            }
        }
    }

    /** Deletes a previously saved upload file if it exists, ignoring cleanup errors. */
    public static void deleteQuietly(String filename) {
        if (filename == null || filename.isBlank() || !isSafeFilename(filename)) {
            return;
        }
        try {
            Path uploadDir = getUploadDir();
            Path target = uploadDir.resolve(filename).normalize();
            if (target.startsWith(uploadDir)) {
                Files.deleteIfExists(target);
            }
        } catch (IOException ignored) {
            // best-effort cleanup
        }
    }

    /** Returns true when {@code filename} is a single safe upload filename without traversal characters. */
    public static boolean isSafeFilename(String filename) {
        if (filename == null || filename.isEmpty() || filename.indexOf('\0') >= 0) {
            return false;
        }
        if (filename.contains("/") || filename.contains("\\") || filename.contains("..")) {
            return false;
        }
        return SAFE_FILENAME.matcher(filename).matches();
    }

    /** Resolves a validated single filename inside {@link #getUploadDir()}, or null if unsafe. */
    public static Path resolveExistingSafePath(String filename) {
        if (!isSafeFilename(filename)) {
            return null;
        }
        Path uploadDir = getUploadDir();
        Path resolved = uploadDir.resolve(filename).normalize();
        if (!resolved.startsWith(uploadDir)) {
            return null;
        }
        return resolved;
    }

    /** Returns the HTTP Content-Type for a safe image filename, or null if unsupported. */
    public static String contentTypeForFilename(String filename) {
        if (filename == null) {
            return null;
        }
        String lower = filename.toLowerCase(Locale.ROOT);
        if (lower.endsWith(".jpg") || lower.endsWith(".jpeg")) {
            return ImageType.JPEG.mimeType;
        }
        if (lower.endsWith(".png")) {
            return ImageType.PNG.mimeType;
        }
        if (lower.endsWith(".webp")) {
            return ImageType.WEBP.mimeType;
        }
        return null;
    }

    private static ImageType parseAllowedMimeType(String rawContentType) {
        if (rawContentType == null) {
            return null;
        }
        String base = rawContentType;
        int semi = base.indexOf(';');
        if (semi >= 0) {
            base = base.substring(0, semi);
        }
        base = base.trim().toLowerCase(Locale.ROOT);
        switch (base) {
            case "image/jpeg":
            case "image/jpg":
                return ImageType.JPEG;
            case "image/png":
                return ImageType.PNG;
            case "image/webp":
                return ImageType.WEBP;
            default:
                return null;
        }
    }

    private static boolean matchesMagicBytes(ImageType expected, byte[] b, int len) {
        switch (expected) {
            case JPEG:
                return len >= 3
                        && (b[0] & 0xFF) == 0xFF
                        && (b[1] & 0xFF) == 0xD8
                        && (b[2] & 0xFF) == 0xFF;
            case PNG:
                return len >= 8
                        && (b[0] & 0xFF) == 0x89
                        && b[1] == 'P'
                        && b[2] == 'N'
                        && b[3] == 'G'
                        && (b[4] & 0xFF) == 0x0D
                        && (b[5] & 0xFF) == 0x0A
                        && (b[6] & 0xFF) == 0x1A
                        && (b[7] & 0xFF) == 0x0A;
            case WEBP:
                return len >= 12
                        && b[0] == 'R' && b[1] == 'I' && b[2] == 'F' && b[3] == 'F'
                        && b[8] == 'W' && b[9] == 'E' && b[10] == 'B' && b[11] == 'P';
            default:
                return false;
        }
    }

    private static int readUpTo(InputStream in, byte[] buf) throws IOException {
        int total = 0;
        while (total < buf.length) {
            int n = in.read(buf, total, buf.length - total);
            if (n == -1) {
                break;
            }
            total += n;
        }
        return total;
    }
}
