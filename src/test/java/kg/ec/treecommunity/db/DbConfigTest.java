package kg.ec.treecommunity.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Database settings: building, checking, saving (no database needed). */
class DbConfigTest {

    @Test void defaultsPointToLocalTreeCommunity() {
        DbConfig d = DbConfig.defaults();
        assertEquals("jdbc:postgresql://localhost:5432/tree_community", d.url());
        assertEquals("localhost", d.host());
        assertEquals(5432, d.port());
        assertEquals("tree_community", d.database());
    }

    @Test void fieldsAreChecked() {
        assertEquals("jdbc:postgresql://db.local:6543/my_db", DbConfig.of(" db.local ", "6543", "my_db", "me", "pw").url());
        assertThrows(IllegalArgumentException.class, () -> DbConfig.of("", "5432", "db", "u", "p"));
        assertThrows(IllegalArgumentException.class, () -> DbConfig.of("localhost", "port", "db", "u", "p"));
        assertThrows(IllegalArgumentException.class, () -> DbConfig.of("localhost", "0", "db", "u", "p"));
        assertThrows(IllegalArgumentException.class, () -> DbConfig.of("localhost", "5432", "bad-name;", "u", "p"));
        assertThrows(IllegalArgumentException.class, () -> DbConfig.of("localhost", "5432", "db", " ", "p"));
        assertThrows(IllegalArgumentException.class, () -> new DbConfig("jdbc:mysql://x/db", "u", "p"));
    }

    @Test void saveAndReadBack(@TempDir Path dir) throws Exception {
        Path file = dir.resolve("sub/db.properties");
        DbConfig c = DbConfig.of("127.0.0.1", "5433", "garden", "edo", "p@ss=word");
        c.save(file);
        assertTrue(Files.readString(file).contains("db.url=jdbc\\:postgresql\\://127.0.0.1\\:5433/garden"));
        assertEquals(5433, c.port());
        assertEquals("garden", c.database());
    }

    @Test void passwordIsNotPrinted() {
        assertFalse(DbConfig.of("localhost", "5432", "db", "u", "secret!").toString().contains("secret!"));
    }
}
