package com.recipeplatform.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import org.junit.jupiter.api.Test;

/** Unit tests for {@link PasswordUtil}. */
class PasswordUtilTest {

    @Test
    void hashUses600kIterationsAndVerifiesRoundTrip() {
        String hashed = PasswordUtil.hash("password123");

        String[] parts = hashed.split("\\$");
        assertEquals(4, parts.length);
        assertEquals("pbkdf2_sha256", parts[0]);
        assertEquals("600000", parts[1]);
        assertNotEquals("password123", hashed);

        assertTrue(PasswordUtil.verify("password123", hashed));
        assertFalse(PasswordUtil.verify("wrongPassword", hashed));
        assertFalse(PasswordUtil.verify("", hashed));
        assertFalse(PasswordUtil.verify(null, hashed));
        assertFalse(PasswordUtil.verify("password123", null));
        assertFalse(PasswordUtil.needsRehash(hashed));
    }

    @Test
    void legacy20kFormatStillVerifiesAndTriggersRehash() throws GeneralSecurityException {
        byte[] salt = "1234567890abcdef".getBytes(StandardCharsets.UTF_8);
        PBEKeySpec spec = new PBEKeySpec("legacyPass!".toCharArray(), salt, 20_000, 256);
        byte[] derived = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        String legacyStored = Base64.getEncoder().encodeToString(salt)
                + ":" + Base64.getEncoder().encodeToString(derived);

        assertTrue(PasswordUtil.verify("legacyPass!", legacyStored));
        assertFalse(PasswordUtil.verify("otherPass", legacyStored));
        assertTrue(PasswordUtil.needsRehash(legacyStored));
    }

    @Test
    void needsRehashDetectsLowerIterationsAndMalformedHashes() {
        assertTrue(PasswordUtil.needsRehash("pbkdf2_sha256$20000$c2FsdA==$aGFzaA=="));
        assertTrue(PasswordUtil.needsRehash("pbkdf2_sha256$notanumber$c2FsdA==$aGFzaA=="));
        assertTrue(PasswordUtil.needsRehash("pbkdf2_sha256$600000$onlythree"));
        assertTrue(PasswordUtil.needsRehash(""));
        assertTrue(PasswordUtil.needsRehash(null));
        assertFalse(PasswordUtil.needsRehash("pbkdf2_sha256$600000$c2FsdA==$aGFzaA=="));
    }
}
