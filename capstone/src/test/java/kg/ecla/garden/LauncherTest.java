package kg.ecla.garden;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

/** Program arguments that choose the database file (used by the "second account" shortcut). */
class LauncherTest {

    @AfterEach void forget() {
        System.clearProperty("garden.db");
    }

    @Test void secondAccountHasItsOwnFile() {
        String home = Path.of("home", "edo").toString();
        assertEquals(Path.of(home, ".garden-registry", "second.db").toString(), Launcher.chooseDatabase(new String[] {"--second"}, home));
        assertEquals(Path.of(home, ".garden-registry", "second.db").toString(), System.getProperty("garden.db"));
    }

    @Test void anyFileWithDb() {
        assertEquals("demo.db", Launcher.chooseDatabase(new String[] {"--db=demo.db"}, "home"));
    }

    @Test void noArgumentsKeepTheNormalFile() {
        assertNull(Launcher.chooseDatabase(new String[0], "home"));
        assertNull(System.getProperty("garden.db"));
    }
}
