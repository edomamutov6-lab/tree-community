package kg.ecla.garden.security;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;
import javax.crypto.AEADBadTagException;
import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

/**
 * Encrypts sensitive column values with AES-256-GCM.
 * The key is derived from the user's password with PBKDF2 (its own salt, not the one of the password hash)
 * and lives only in memory; {@link #forget()} wipes it on logout.
 * Stored form: "v1:" + Base64(12-byte random IV + ciphertext + 16-byte tag).
 * The column name is used as associated data, so a value copied into another column does not decrypt.
 */
public final class FieldCipher {

    /** Every encrypted value starts with this, so plain old values can be found and encrypted. */
    public static final String PREFIX = "v1:";
    private static final String TRANSFORMATION = "AES/GCM/NoPadding";
    private static final int IV_BYTES = 12;
    private static final int TAG_BITS = 128;
    private static final int KEY_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final byte[] key;
    private boolean forgotten;

    private FieldCipher(byte[] key) {
        if (key.length != KEY_BYTES) throw new IllegalArgumentException("AES-256 needs a 32-byte key");
        this.key = key.clone();
    }

    /** The key for this password: PBKDF2-HMAC-SHA256(password, keySalt, iterations), 256 bits. */
    public static FieldCipher fromPassword(char[] password, byte[] keySalt, int iterations) {
        byte[] derived = PasswordHasher.hash(password, keySalt, iterations);
        try {
            return new FieldCipher(derived);
        } finally {
            Arrays.fill(derived, (byte) 0);
        }
    }

    /** A cipher with a given key (for tests). */
    public static FieldCipher ofKey(byte[] key) {
        return new FieldCipher(key);
    }

    public static boolean isEncrypted(String stored) {
        return stored != null && stored.startsWith(PREFIX);
    }

    /** Encrypts a value of the given column, e.g. encrypt("edo@mail.kg", "members.email"). A new IV every time. */
    public String encrypt(String plain, String column) {
        byte[] iv = new byte[IV_BYTES];
        RANDOM.nextBytes(iv);
        try {
            Cipher c = Cipher.getInstance(TRANSFORMATION);
            c.init(Cipher.ENCRYPT_MODE, new SecretKeySpec(key(), "AES"), new GCMParameterSpec(TAG_BITS, iv));
            c.updateAAD(column.getBytes(StandardCharsets.UTF_8));
            byte[] sealed = c.doFinal(plain.getBytes(StandardCharsets.UTF_8));
            byte[] out = new byte[IV_BYTES + sealed.length];
            System.arraycopy(iv, 0, out, 0, IV_BYTES);
            System.arraycopy(sealed, 0, out, IV_BYTES, sealed.length);
            return PREFIX + Base64.getEncoder().encodeToString(out);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES-GCM is not available in this Java", e);
        }
    }

    /**
     * Decrypts a stored value of the given column.
     *
     * @throws CryptoException when the value was changed, belongs to another column or another key
     */
    public String decrypt(String stored, String column) {
        if (!isEncrypted(stored)) throw new CryptoException("The value in " + column + " is not encrypted.");
        byte[] in;
        try {
            in = Base64.getDecoder().decode(stored.substring(PREFIX.length()));
        } catch (IllegalArgumentException e) {
            throw new CryptoException("The value in " + column + " is damaged.");
        }
        if (in.length < IV_BYTES + TAG_BITS / 8) throw new CryptoException("The value in " + column + " is damaged.");
        try {
            Cipher c = Cipher.getInstance(TRANSFORMATION);
            c.init(Cipher.DECRYPT_MODE, new SecretKeySpec(key(), "AES"), new GCMParameterSpec(TAG_BITS, in, 0, IV_BYTES));
            c.updateAAD(column.getBytes(StandardCharsets.UTF_8));
            byte[] plain = c.doFinal(in, IV_BYTES, in.length - IV_BYTES);
            return new String(plain, StandardCharsets.UTF_8);
        } catch (AEADBadTagException e) {
            throw new CryptoException("The value in " + column + " can't be decrypted: it was changed or saved with another password.");
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("AES-GCM is not available in this Java", e);
        }
    }

    /** Wipes the key (on logout). The cipher can't be used afterwards. */
    public void forget() {
        Arrays.fill(key, (byte) 0);
        forgotten = true;
    }

    private byte[] key() {
        if (forgotten) throw new IllegalStateException("The key was wiped on logout.");
        return key;
    }

    /** A value could not be decrypted. */
    public static class CryptoException extends RuntimeException {
        public CryptoException(String message) {
            super(message);
        }
    }
}
