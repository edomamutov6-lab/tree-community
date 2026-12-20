package kg.ecla.garden.security;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Arrays;
import org.junit.jupiter.api.Test;

/** Salted PBKDF2: the same password gives the same hash only with the same salt. Few iterations keep the test fast. */
class PasswordHasherTest {

    private static final int FAST = 1_000;

    @Test void rightPasswordMatchesWrongDoesNot() {
        byte[] salt = PasswordHasher.newSalt();
        byte[] hash = PasswordHasher.hash("garden2026".toCharArray(), salt, FAST);
        assertTrue(PasswordHasher.matches("garden2026".toCharArray(), salt, FAST, hash));
        assertFalse(PasswordHasher.matches("Garden2026".toCharArray(), salt, FAST, hash), "case matters");
        assertFalse(PasswordHasher.matches("garden2026".toCharArray(), salt, FAST + 1, hash), "iterations matter");
    }

    @Test void saltMakesEqualPasswordsLookDifferent() {
        byte[] a = PasswordHasher.hash("same-password1".toCharArray(), PasswordHasher.newSalt(), FAST);
        byte[] b = PasswordHasher.hash("same-password1".toCharArray(), PasswordHasher.newSalt(), FAST);
        assertFalse(Arrays.equals(a, b));
    }

    @Test void sizes() {
        assertEquals(PasswordHasher.SALT_BYTES, PasswordHasher.newSalt().length);
        assertEquals(32, PasswordHasher.hash("x".toCharArray(), PasswordHasher.newSalt(), FAST).length, "256 bits");
    }

    @Test void knownAnswer() {
        // RFC 7914 test vector for PBKDF2-HMAC-SHA256: P="passwd", S="salt", c=1, first 32 bytes
        byte[] expected = java.util.HexFormat.of().parseHex("55ac046e56e3089fec1691c22544b605f94185216dde0465e68b9d57c20dacbc");
        assertArrayEquals(expected, PasswordHasher.hash("passwd".toCharArray(), "salt".getBytes(), 1));
    }

    @Test void base64RoundTrip() {
        byte[] salt = PasswordHasher.newSalt();
        assertArrayEquals(salt, PasswordHasher.decode(PasswordHasher.encode(salt)));
    }
}
