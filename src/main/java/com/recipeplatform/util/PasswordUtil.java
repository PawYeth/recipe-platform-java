package com.recipeplatform.util;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.Objects;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Password hashing with PBKDF2WithHmacSHA256 and a random salt, so plain passwords are never stored.
 * <p>
 * Current stored format: {@code pbkdf2_sha256$<iterations>$<saltB64>$<hashB64>}.
 * Legacy format ({@code <saltB64>:<hashB64>} at 20,000 iterations) is still verified on login
 * and transparently upgraded via {@link #needsRehash(String)}.
 */
public final class PasswordUtil {

    /** OWASP minimum recommended iterations for PBKDF2-HMAC-SHA256 (targets ~100-500 ms per hash). */
    public static final int DEFAULT_ITERATIONS = 600_000;

    private static final int LEGACY_ITERATIONS = 20_000;
    private static final String FORMAT_PREFIX = "pbkdf2_sha256";
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final int SALT_BYTES = 16;
    private static final int KEY_BITS = 256;
    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    private PasswordUtil() {
    }

    /** Creates a self-describing salted PBKDF2 hash safe to store in the database. */
    public static String hash(String password) {
        return hash(password, DEFAULT_ITERATIONS);
    }

    static String hash(String password, int iterations) {
        Objects.requireNonNull(password, "Password must not be null");
        if (iterations < 1) {
            throw new IllegalArgumentException("Iterations must be positive");
        }
        byte[] salt = new byte[SALT_BYTES];
        SECURE_RANDOM.nextBytes(salt);
        byte[] hash = pbkdf2(password.toCharArray(), salt, iterations, KEY_BITS);
        Base64.Encoder encoder = Base64.getEncoder();
        return FORMAT_PREFIX + "$" + iterations + "$"
                + encoder.encodeToString(salt) + "$" + encoder.encodeToString(hash);
    }

    /**
     * Checks a typed password against a stored hash (supports both the current self-describing
     * format and the legacy 20,000-iteration {@code salt:hash} format) using constant-time comparison.
     */
    public static boolean verify(String password, String stored) {
        if (password == null || stored == null || stored.isEmpty()) {
            return false;
        }
        if (stored.startsWith(FORMAT_PREFIX + "$")) {
            return verifySelfDescribing(password, stored);
        }
        return verifyLegacy(password, stored);
    }

    /**
     * Returns {@code true} when {@code stored} uses the legacy format or fewer iterations than
     * {@link #DEFAULT_ITERATIONS}, indicating it should be re-hashed after a successful login.
     */
    public static boolean needsRehash(String stored) {
        if (stored == null || !stored.startsWith(FORMAT_PREFIX + "$")) {
            return true;
        }
        String[] parts = stored.split("\\$", -1);
        if (parts.length != 4) {
            return true;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            return iterations < DEFAULT_ITERATIONS;
        } catch (NumberFormatException e) {
            return true;
        }
    }

    private static boolean verifySelfDescribing(String password, String stored) {
        String[] parts = stored.split("\\$", -1);
        if (parts.length != 4 || !FORMAT_PREFIX.equals(parts[0])) {
            return false;
        }
        try {
            int iterations = Integer.parseInt(parts[1]);
            if (iterations < 1) {
                return false;
            }
            Base64.Decoder decoder = Base64.getDecoder();
            byte[] salt = decoder.decode(parts[2]);
            byte[] expected = decoder.decode(parts[3]);
            if (salt.length == 0 || expected.length == 0) {
                return false;
            }
            byte[] actual = pbkdf2(password.toCharArray(), salt, iterations, KEY_BITS);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static boolean verifyLegacy(String password, String stored) {
        String[] parts = stored.split(":", -1);
        if (parts.length != 2) {
            return false;
        }
        try {
            Base64.Decoder decoder = Base64.getDecoder();
            byte[] salt = decoder.decode(parts[0]);
            byte[] expected = decoder.decode(parts[1]);
            if (salt.length == 0 || expected.length == 0) {
                return false;
            }
            byte[] actual = pbkdf2(password.toCharArray(), salt, LEGACY_ITERATIONS, KEY_BITS);
            return MessageDigest.isEqual(expected, actual);
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    private static byte[] pbkdf2(char[] password, byte[] salt, int iterations, int keyBits) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, keyBits);
        try {
            SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);
            return factory.generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing is not available", e);
        } finally {
            spec.clearPassword();
        }
    }

    /**
     * Benchmarks PBKDF2-HMAC-SHA256 hashing speed on the current machine.
     * Run with: {@code java -cp target/classes com.recipeplatform.util.PasswordUtil}
     */
    public static void main(String[] args) {
        String sample = "benchmark-password-123";
        // Warm up JIT before timing
        String warmupHash = hash(sample);
        if (!verify(sample, warmupHash) || needsRehash(warmupHash)) {
            throw new IllegalStateException("Self-check failed");
        }

        int runs = 5;
        long startNs = System.nanoTime();
        for (int i = 0; i < runs; i++) {
            hash(sample);
        }
        long elapsedNs = System.nanoTime() - startNs;
        double avgMs = (elapsedNs / 1_000_000.0) / runs;
        System.out.printf("PBKDF2WithHmacSHA256 (%d iterations, %d-bit key): %.1f ms/hash (avg over %d runs)%n",
                DEFAULT_ITERATIONS, KEY_BITS, avgMs, runs);
    }
}
