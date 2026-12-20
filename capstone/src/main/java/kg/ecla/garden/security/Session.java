package kg.ecla.garden.security;

/**
 * Who is logged in, and the AES key made from their password. It lives only in memory:
 * the key is never saved, and {@link #end()} wipes it on logout.
 */
public record Session(int userId, String username, FieldCipher cipher) {

    /** Logout: the key bytes are overwritten with zeros. */
    public void end() {
        cipher.forget();
    }
}
