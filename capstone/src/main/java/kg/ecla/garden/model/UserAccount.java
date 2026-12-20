package kg.ecla.garden.model;

import java.time.LocalDateTime;

/**
 * The account that may open the app, as stored in the users table.
 * passwordHash, salt and keySalt (salt of the AES key) are Base64 text; lockedUntil is null when the account is not locked.
 */
public record UserAccount(int id, String username, String passwordHash, String salt, String keySalt, int iterations,
                          int failedLogins, LocalDateTime lockedUntil) {
}
