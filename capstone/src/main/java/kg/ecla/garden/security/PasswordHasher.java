package kg.ecla.garden.security;

import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Turns a password into a salted PBKDF2 hash, so the password itself is never stored.
 * Algorithm: PBKDF2 with HMAC-SHA256, a random 16-byte salt per account, 600 000 iterations
 * (OWASP Password Storage Cheat Sheet), 256-bit result.
 */
public final class PasswordHasher {

    /** Iterations for real accounts. Each check takes a fraction of a second, which slows down guessing. */
    public static final int ITERATIONS = 600_000;
    public static final int SALT_BYTES = 16;
    private static final int HASH_BITS = 256;
    private static final String ALGORITHM = "PBKDF2WithHmacSHA256";
    private static final SecureRandom RANDOM = new SecureRandom();

    private PasswordHasher() {
    }

    /** A new random salt: two accounts with the same password get different hashes. */
    public static byte[] newSalt() {
        byte[] salt = new byte[SALT_BYTES];
        RANDOM.nextBytes(salt);
        return salt;
    }

    /** PBKDF2(password, salt, iterations). The caller should clear the password array afterwards. */
    public static byte[] hash(char[] password, byte[] salt, int iterations) {
        PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, HASH_BITS);
        try {
            return SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("PBKDF2 is not available in this Java", e);
        } finally {
            spec.clearPassword();
        }
    }

    /**
     * True when the password gives the stored hash. MessageDigest.isEqual compares in constant time,
     * so the time it takes does not tell how many bytes matched.
     */
    public static boolean matches(char[] password, byte[] salt, int iterations, byte[] expectedHash) {
        byte[] actual = hash(password, salt, iterations);
        try {
            return MessageDigest.isEqual(actual, expectedHash);
        } finally {
            Arrays.fill(actual, (byte) 0);
        }
    }

    /** Bytes as text for a TEXT column. */
    public static String encode(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }

    public static byte[] decode(String text) {
        return Base64.getDecoder().decode(text);
    }
}
