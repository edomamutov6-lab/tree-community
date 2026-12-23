package kg.ecla.garden.security;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Base64;
import org.junit.jupiter.api.Test;

/** AES-GCM for column values: round trip, random IV, tampering, wrong key, wrong column, wiped key. */
class FieldCipherTest {

    private static final byte[] KEY = new byte[32];
    private final FieldCipher cipher = FieldCipher.ofKey(KEY);

    @Test void roundTrip() {
        String stored = cipher.encrypt("edo@mail.kg", "members.email");
        assertTrue(stored.startsWith(FieldCipher.PREFIX));
        assertFalse(stored.contains("edo"), "the email is not readable in the database");
        assertEquals("edo@mail.kg", cipher.decrypt(stored, "members.email"));
        assertEquals("Ош, Парк Навои", cipher.decrypt(cipher.encrypt("Ош, Парк Навои", "trees.location"), "trees.location"));
        assertEquals("", cipher.decrypt(cipher.encrypt("", "trees.location"), "trees.location"));
    }

    @Test void storedValueIsIvThenCiphertextThenTag() {
        String stored = cipher.encrypt("abc", "trees.location");
        byte[] raw = Base64.getDecoder().decode(stored.substring(FieldCipher.PREFIX.length()));
        assertEquals(12 + 3 + 16, raw.length, "12-byte IV + 3 bytes of text + 16-byte GCM tag");
    }

    @Test void sameValueEncryptsDifferentlyEachTime() {
        assertNotEquals(cipher.encrypt("Park", "trees.location"), cipher.encrypt("Park", "trees.location"));
    }

    @Test void changedValueIsDetected() {
        String stored = cipher.encrypt("Park", "trees.location");
        byte[] raw = Base64.getDecoder().decode(stored.substring(3));
        raw[raw.length - 1] ^= 1; // flip one bit
        String changed = FieldCipher.PREFIX + Base64.getEncoder().encodeToString(raw);
        assertThrows(FieldCipher.CryptoException.class, () -> cipher.decrypt(changed, "trees.location"));
        assertThrows(FieldCipher.CryptoException.class, () -> cipher.decrypt("v1:not base64!", "trees.location"));
        assertThrows(FieldCipher.CryptoException.class, () -> cipher.decrypt("v1:AAAA", "trees.location"));
        assertThrows(FieldCipher.CryptoException.class, () -> cipher.decrypt("Park", "trees.location"), "plain text");
    }

    @Test void otherKeyOrOtherColumnCannotDecrypt() {
        String stored = cipher.encrypt("edo@mail.kg", "members.email");
        byte[] otherKey = new byte[32];
        otherKey[0] = 1;
        assertThrows(FieldCipher.CryptoException.class, () -> FieldCipher.ofKey(otherKey).decrypt(stored, "members.email"));
        assertThrows(FieldCipher.CryptoException.class, () -> cipher.decrypt(stored, "trees.location"));
    }

    @Test void keyFromPasswordDependsOnPasswordAndSalt() {
        byte[] salt = PasswordHasher.newSalt();
        String stored = FieldCipher.fromPassword("garden2026".toCharArray(), salt, 1000).encrypt("x", "c");
        assertEquals("x", FieldCipher.fromPassword("garden2026".toCharArray(), salt, 1000).decrypt(stored, "c"));
        assertThrows(FieldCipher.CryptoException.class,
                () -> FieldCipher.fromPassword("garden2027".toCharArray(), salt, 1000).decrypt(stored, "c"));
        assertThrows(FieldCipher.CryptoException.class,
                () -> FieldCipher.fromPassword("garden2026".toCharArray(), PasswordHasher.newSalt(), 1000).decrypt(stored, "c"));
    }

    @Test void wipedKeyCannotBeUsed() {
        FieldCipher c = FieldCipher.ofKey(new byte[32]);
        c.forget();
        assertThrows(IllegalStateException.class, () -> c.encrypt("x", "c"));
        assertThrows(IllegalArgumentException.class, () -> FieldCipher.ofKey(new byte[16]), "only AES-256");
    }
}
