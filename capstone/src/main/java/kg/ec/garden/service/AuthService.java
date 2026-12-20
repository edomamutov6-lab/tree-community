package kg.ec.garden.service;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Arrays;
import kg.ec.garden.db.GardenDAO;
import kg.ec.garden.model.UserAccount;
import kg.ec.garden.security.FieldCipher;
import kg.ec.garden.security.PasswordHasher;
import kg.ec.garden.security.Session;

/**
 * The account: created once on the first start, then a login before anything else.
 * Passwords are kept only as salted PBKDF2 hashes. After 5 wrong passwords in a row the login is
 * locked for 30 seconds (as the brief asks); the count and the lock are saved in the database, so restarting the app does not help.
 * Passwords come as char[] and are wiped after use, so they don't stay in memory as Strings.
 * A successful login also derives the AES key for the encrypted columns (PBKDF2 with a second salt).
 */
public class AuthService {

    public static final int MAX_ATTEMPTS = 5;
    public static final Duration LOCK_TIME = Duration.ofSeconds(30);
    public static final int MIN_PASSWORD = 8;
    public static final int MAX_PASSWORD = 64;
    private static final String USERNAME = "[A-Za-z0-9._-]{3,30}";
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm:ss");

    private final GardenDAO dao;
    private final Clock clock;
    private final int iterations;

    public AuthService(GardenDAO dao) {
        this(dao, Clock.systemDefaultZone(), PasswordHasher.ITERATIONS);
    }

    /** For tests: a fixed clock and fewer PBKDF2 iterations. */
    AuthService(GardenDAO dao, Clock clock, int iterations) {
        this.dao = dao;
        this.clock = clock;
        this.iterations = iterations;
    }

    /** False on the very first start: then the app asks to create the account. */
    public boolean hasAccount() {
        return dao.countUsers() > 0;
    }

    /** Creates the one account of the app. Both password arrays are wiped. */
    public Session createAccount(String username, char[] password, char[] repeat) {
        try {
            if (hasAccount()) throw new ValidationException("The account already exists. Log in instead.");
            String name = username(username);
            checkNewPassword(password, repeat);
            byte[] salt = PasswordHasher.newSalt();
            byte[] keySalt = PasswordHasher.newSalt(); // a second salt, so the AES key is not the stored hash
            byte[] hash = PasswordHasher.hash(password, salt, iterations);
            FieldCipher cipher = FieldCipher.fromPassword(password, keySalt, iterations);
            int id = dao.addUser(name, PasswordHasher.encode(hash), PasswordHasher.encode(salt),
                    PasswordHasher.encode(keySalt), iterations);
            return new Session(id, name, cipher);
        } finally {
            wipe(password);
            wipe(repeat);
        }
    }

    /**
     * Checks the user name and password. Wrong ones count towards the lockout.
     *
     * @throws ValidationException with a sentence for the login screen
     */
    public Session login(String username, char[] password) {
        try {
            UserAccount account = dao.findAccount();
            if (account == null) throw new ValidationException("There is no account yet. Create it first.");
            LocalDateTime now = LocalDateTime.now(clock);
            if (account.lockedUntil() != null && now.isBefore(account.lockedUntil())) {
                throw new ValidationException("Too many wrong passwords. Try again after "
                        + TIME.format(account.lockedUntil()) + ".");
            }
            int failed = account.lockedUntil() != null ? 0 : account.failedLogins(); // the lock is over: start again
            if (password == null || password.length == 0) throw new ValidationException("Enter the password.");

            // the hash is always computed, so a wrong user name takes as long as a wrong password
            boolean passwordOk = PasswordHasher.matches(password, PasswordHasher.decode(account.salt()),
                    account.iterations(), PasswordHasher.decode(account.passwordHash()));
            boolean nameOk = username != null && username.strip().equalsIgnoreCase(account.username());
            if (passwordOk && nameOk) {
                dao.saveLoginState(account.id(), 0, null);
                FieldCipher cipher = FieldCipher.fromPassword(password, PasswordHasher.decode(account.keySalt()),
                        account.iterations());
                return new Session(account.id(), account.username(), cipher);
            }

            failed++;
            if (failed >= MAX_ATTEMPTS) {
                LocalDateTime until = now.plus(LOCK_TIME).withNano(0);
                dao.saveLoginState(account.id(), failed, until);
                throw new ValidationException("Wrong user name or password " + MAX_ATTEMPTS + " times. Login is locked for "
                        + LOCK_TIME.toSeconds() + " seconds, until " + TIME.format(until) + ".");
            }
            dao.saveLoginState(account.id(), failed, null);
            int left = MAX_ATTEMPTS - failed;
            throw new ValidationException("Wrong user name or password. " + left + (left == 1 ? " attempt" : " attempts") + " left.");
        } finally {
            wipe(password);
        }
    }

    // ------------------------------------------------------------------ checks

    static String username(String username) {
        String u = username == null ? "" : username.strip();
        if (!u.matches(USERNAME)) {
            throw new ValidationException("User name: 3 to 30 letters, digits, dots, dashes or underscores.");
        }
        return u;
    }

    /** At least 8 characters with a letter and a digit, at most 64, no spaces at the ends, typed the same twice. */
    static void checkNewPassword(char[] password, char[] repeat) {
        if (password == null || password.length < MIN_PASSWORD) {
            throw new ValidationException("Password must have at least " + MIN_PASSWORD + " characters.");
        }
        if (password.length > MAX_PASSWORD) throw new ValidationException("Password can have at most " + MAX_PASSWORD + " characters.");
        boolean letter = false;
        boolean digit = false;
        for (char ch : password) {
            letter |= Character.isLetter(ch);
            digit |= Character.isDigit(ch);
        }
        if (!letter || !digit) throw new ValidationException("Password must have at least one letter and one digit.");
        if (Character.isWhitespace(password[0]) || Character.isWhitespace(password[password.length - 1])) {
            throw new ValidationException("Password can't start or end with a space.");
        }
        if (!Arrays.equals(password, repeat)) throw new ValidationException("The two passwords are different.");
    }

    private static void wipe(char[] secret) {
        if (secret != null) Arrays.fill(secret, '\0');
    }
}
