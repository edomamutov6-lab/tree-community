package kg.ecla.garden.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import kg.ecla.garden.db.GardenDAO;
import kg.ecla.garden.model.UserAccount;
import kg.ecla.garden.security.Session;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** First account, login, lockout after 5 wrong passwords. A movable clock lets the test wait out the lock instantly. */
class AuthServiceTest {

    @TempDir Path folder;
    private GardenDAO dao;
    private MovableClock clock;
    private AuthService auth;

    @BeforeEach void newDatabase() {
        dao = new GardenDAO(folder.resolve("auth.db"));
        dao.createTables();
        clock = new MovableClock(Instant.parse("2026-12-18T04:00:00Z"));
        auth = new AuthService(dao, clock, 1_000);
    }

    private Session create() {
        return auth.createAccount("edo", "garden2026".toCharArray(), "garden2026".toCharArray());
    }

    private static void assertMessage(String part, Runnable action) {
        ValidationException e = assertThrows(ValidationException.class, action::run);
        assertTrue(e.getMessage().contains(part), "\"" + e.getMessage() + "\" should contain \"" + part + "\"");
    }

    @Test void firstStartHasNoAccount() {
        assertFalse(auth.hasAccount());
        assertMessage("Create it first", () -> auth.login("edo", "garden2026".toCharArray()));
        Session s = create();
        assertEquals("edo", s.username());
        assertTrue(auth.hasAccount());
        assertMessage("already exists", this::create);
    }

    @Test void passwordIsStoredOnlyAsSaltedHash() {
        create();
        UserAccount a = dao.findAccount();
        assertFalse(a.passwordHash().contains("garden2026"));
        assertNotEquals(a.passwordHash(), a.salt());
        assertEquals(1_000, a.iterations());
    }

    @Test void rightPasswordLogsIn() {
        create();
        assertEquals("edo", auth.login("edo", "garden2026".toCharArray()).username());
        assertEquals("edo", auth.login(" EDO ", "garden2026".toCharArray()).username(), "user name in any case");
    }

    @Test void passwordArraysAreWiped() {
        char[] password = "garden2026".toCharArray();
        char[] repeat = "garden2026".toCharArray();
        auth.createAccount("edo", password, repeat);
        assertEquals("\0".repeat(10), new String(password));
        assertEquals("\0".repeat(10), new String(repeat));
        char[] login = "garden2026".toCharArray();
        auth.login("edo", login);
        assertEquals("\0".repeat(10), new String(login));
    }

    @Test void wrongPasswordsCountDown() {
        create();
        assertMessage("4 attempts left", () -> auth.login("edo", "wrong-pass1".toCharArray()));
        assertMessage("3 attempts left", () -> auth.login("someone", "garden2026".toCharArray()));
        assertMessage("2 attempts left", () -> auth.login("edo", "wrong-pass1".toCharArray()));
        auth.login("edo", "garden2026".toCharArray());
        assertEquals(0, dao.findAccount().failedLogins(), "a good login resets the count");
    }

    @Test void wrongNameAndWrongPasswordGiveTheSameMessage() {
        create();
        ValidationException badName = assertThrows(ValidationException.class,
                () -> auth.login("someone", "garden2026".toCharArray()));
        ValidationException badPassword = assertThrows(ValidationException.class,
                () -> auth.login("edo", "wrong-pass1".toCharArray()));
        assertEquals("Invalid username or password. 4 attempts left.", badName.getMessage());
        assertEquals("Invalid username or password. 3 attempts left.", badPassword.getMessage());
    }

    @Test void fiveWrongPasswordsLockForThirtySeconds() {
        create();
        for (int i = 1; i < AuthService.MAX_ATTEMPTS; i++) {
            assertThrows(ValidationException.class, () -> auth.login("edo", "wrong-pass1".toCharArray()));
        }
        assertMessage("locked for 30 seconds, until 04:00:30", () -> auth.login("edo", "wrong-pass1".toCharArray()));
        assertMessage("Try again after", () -> auth.login("edo", "garden2026".toCharArray()));

        AuthService afterRestart = new AuthService(dao, clock, 1_000);
        assertMessage("Try again after", () -> afterRestart.login("edo", "garden2026".toCharArray()));

        clock.move(Duration.ofSeconds(29));
        assertMessage("Try again after", () -> auth.login("edo", "garden2026".toCharArray()));
        clock.move(Duration.ofSeconds(1));
        assertEquals("edo", auth.login("edo", "garden2026".toCharArray()).username(), "the lock is over");
        assertEquals(null, dao.findAccount().lockedUntil());
    }

    @Test void lastAttemptIsWrittenInTheSingular() {
        create();
        for (int i = 1; i < AuthService.MAX_ATTEMPTS - 1; i++) {
            assertThrows(ValidationException.class, () -> auth.login("edo", "wrong-pass1".toCharArray()));
        }
        ValidationException e = assertThrows(ValidationException.class, () -> auth.login("edo", "wrong-pass1".toCharArray()));
        assertEquals("Invalid username or password. 1 attempt left.", e.getMessage());
    }

    @Test void afterTheLockTheCountStartsAgain() {
        create();
        for (int i = 0; i < AuthService.MAX_ATTEMPTS; i++) {
            assertThrows(ValidationException.class, () -> auth.login("edo", "wrong-pass1".toCharArray()));
        }
        clock.move(AuthService.LOCK_TIME);
        assertMessage("4 attempts left", () -> auth.login("edo", "wrong-pass1".toCharArray()));
    }

    @Test void sameKeyAfterLoggingInAgainAndWipedOnLogout() {
        Session first = create();
        String stored = first.cipher().encrypt("edo@mail.kg", "members.email");
        first.end();
        assertThrows(IllegalStateException.class, () -> first.cipher().decrypt(stored, "members.email"), "key wiped");
        Session again = auth.login("edo", "garden2026".toCharArray());
        assertEquals("edo@mail.kg", again.cipher().decrypt(stored, "members.email"), "the password gives the same key");
    }

    @Test void thePasswordItselfIsNeverInTheFile() throws Exception {
        create();
        String text = new String(java.nio.file.Files.readAllBytes(dao.getFile()), java.nio.charset.StandardCharsets.ISO_8859_1);
        assertFalse(text.contains("garden2026"), "only the salted hash is stored");
        assertTrue(text.contains(dao.findAccount().passwordHash()), "the hash is there");
    }

    @Test void keySaltIsNotThePasswordSalt() {
        create();
        UserAccount a = dao.findAccount();
        assertNotEquals(a.salt(), a.keySalt());
    }

    @Test void newPasswordRules() {
        assertMessage("at least 8", () -> AuthService.checkNewPassword("abc1".toCharArray(), "abc1".toCharArray()));
        assertMessage("one letter and one digit", () -> AuthService.checkNewPassword("abcdefgh".toCharArray(), "abcdefgh".toCharArray()));
        assertMessage("one letter and one digit", () -> AuthService.checkNewPassword("12345678".toCharArray(), "12345678".toCharArray()));
        assertMessage("start or end with a space", () -> AuthService.checkNewPassword(" garden2026".toCharArray(), " garden2026".toCharArray()));
        assertMessage("at most 64", () -> AuthService.checkNewPassword(("a1" + "x".repeat(63)).toCharArray(), null));
        assertMessage("different", () -> AuthService.checkNewPassword("garden2026".toCharArray(), "garden2027".toCharArray()));
        AuthService.checkNewPassword("garden 2026".toCharArray(), "garden 2026".toCharArray()); // a space inside is fine
    }

    @Test void userNameRules() {
        assertEquals("edo.m", AuthService.username("  edo.m "));
        assertMessage("3 to 30", () -> AuthService.username("ed"));
        assertMessage("3 to 30", () -> AuthService.username("edo m"));
        assertMessage("3 to 30", () -> AuthService.username(null));
    }

    @Test void emptyPasswordDoesNotCount() {
        create();
        assertMessage("Enter the password", () -> auth.login("edo", new char[0]));
        assertEquals(0, dao.findAccount().failedLogins());
    }

    /** A clock that the test moves forward by hand. */
    private static final class MovableClock extends Clock {
        private Instant now;

        MovableClock(Instant start) {
            now = start;
        }

        void move(Duration d) {
            now = now.plus(d);
        }

        @Override public ZoneId getZone() {
            return ZoneId.of("UTC");
        }

        @Override public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override public Instant instant() {
            return now;
        }
    }
}
