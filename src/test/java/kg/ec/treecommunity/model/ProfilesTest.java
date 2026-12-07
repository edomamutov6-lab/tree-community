package kg.ec.treecommunity.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import kg.ec.treecommunity.db.Database;
import kg.ec.treecommunity.db.ProfileDao;
import kg.ec.treecommunity.db.TestDb;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Profiles stored in PostgreSQL: create, sign in, validation, password hashing, color. */
class ProfilesTest {

    private Database db;
    private Profiles profiles;

    @BeforeEach void setUp() {
        db = TestDb.fresh();
        profiles = new Profiles(new ProfileDao(db));
    }

    @Test void createAndSignInAfterRestart() {
        Profiles.Profile edo = profiles.create("Edo", "secret1", "#E91E63");
        assertTrue(edo.id() > 0);
        assertTrue(edo.roomCode().matches("[0-9]{4}"));
        assertEquals("#e91e63", edo.flowerColor());

        // a new object = the app was restarted: the data comes from the database
        Profiles restarted = new Profiles(new ProfileDao(db));
        Profiles.Profile again = restarted.signIn(" edo ", "secret1");
        assertEquals(edo, again);
        assertEquals(List.of("Edo"), restarted.names());
    }

    @Test void passwordIsStoredOnlyAsHash() {
        profiles.create("Edo", "secret1", "#e91e63");
        assertEquals(0, TestDb.count(db, "SELECT COUNT(*) FROM profiles WHERE password_hash LIKE '%secret1%' "
                + "OR password_salt LIKE '%secret1%'"));
        assertEquals(1, TestDb.count(db, "SELECT COUNT(*) FROM profiles WHERE length(password_hash) = 44"));
    }

    @Test void wrongInputGivesClearMessages() {
        profiles.create("Edo", "secret1", "#e91e63");
        assertMessage("already taken", () -> profiles.create("EDO", "another", "#7e57c2"));
        assertMessage("at least 4", () -> profiles.create("Ann", "12", "#7e57c2"));
        assertMessage("1 to 30", () -> profiles.create("   ", "secret", "#7e57c2"));
        assertMessage("1 to 30", () -> profiles.create("x".repeat(31), "secret", "#7e57c2"));
        assertMessage("letters, digits", () -> profiles.create("Ann; DROP TABLE", "secret", "#7e57c2"));
        assertMessage("space", () -> profiles.create("Ann", " secret", "#7e57c2"));
        assertMessage("flower color", () -> profiles.create("Ann", "secret", "red"));
        assertMessage("Wrong password", () -> profiles.signIn("Edo", "wrong"));
        assertMessage("No profile", () -> profiles.signIn("Nobody", "secret1"));
        assertMessage("Enter your name", () -> profiles.signIn(" ", "secret1"));
        assertMessage("Enter your password", () -> profiles.signIn("Edo", ""));
        assertEquals(1, profiles.names().size(), "nothing wrong was saved");
    }

    @Test void namesInOtherLanguagesWork() {
        Profiles.Profile p = profiles.create("Элдияр", "secret1", "#26a69a");
        assertEquals("Элдияр", profiles.signIn("элдияр", "secret1").name());
        assertEquals(p.id(), profiles.signIn("ЭЛДИЯР", "secret1").id());
    }

    @Test void changeColorIsSaved() {
        Profiles.Profile edo = profiles.create("Edo", "secret1", "#e91e63");
        Profiles.Profile blue = profiles.changeColor(edo, "#42A5F5");
        assertEquals("#42a5f5", blue.flowerColor());
        assertEquals("#42a5f5", profiles.signIn("Edo", "secret1").flowerColor());
        assertMessage("flower color", () -> profiles.changeColor(edo, "blue"));
    }

    static void assertMessage(String part, Runnable action) {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, action::run);
        assertTrue(e.getMessage().contains(part), "message \"" + e.getMessage() + "\" should contain \"" + part + "\"");
    }
}
