package kg.ecla.garden.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import kg.ecla.garden.security.FieldCipher;
import kg.ecla.garden.service.GardenService;
import kg.ecla.garden.service.ValidationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Back up, change the data, restore: the old data is back. Wrong files change nothing. */
class BackupTest {

    @TempDir Path folder;
    private GardenDAO dao;
    private GardenService service;

    @BeforeEach void database() {
        dao = new GardenDAO(folder.resolve("garden.db"));
        dao.createTables();
        dao.addUser("edo", "HASH", "SALT", "KEYSALT", 1000); // a backup must contain the account
        service = new GardenService(dao, FieldCipher.ofKey(new byte[32]));
    }

    @Test void backupAndRestore() throws Exception {
        var edo = service.addMember("Edo", "edo@mail.kg");
        service.addTree("Apple", "Yard", LocalDate.now(), edo);
        Path backup = folder.resolve("my backup.db");
        service.backup(backup);
        assertTrue(Files.size(backup) > 0);

        service.addMember("Ann", "ann@mail.kg");
        service.deleteTree(service.trees().get(0));
        assertEquals(2, service.members().size());

        service.restore(backup);
        assertEquals(1, service.members().size(), "Ann is gone again");
        assertEquals("edo@mail.kg", service.members().get(0).getEmail(), "still encrypted and readable with the same key");
        assertEquals("Yard", service.trees().get(0).getLocation(), "the deleted tree is back");
        assertTrue(Files.exists(folder.resolve("garden.db.before-restore")), "the replaced data is kept");
        assertTrue(Files.exists(backup), "the backup file itself is not changed or moved");
    }

    @Test void encryptedColumnsStayEncryptedInTheBackup() throws Exception {
        var edo = service.addMember("Edo", "edo@mail.kg");
        service.addTree("Apple", "School yard", LocalDate.now(), edo);
        service.backup(backup());
        String text = new String(Files.readAllBytes(backup()), java.nio.charset.StandardCharsets.ISO_8859_1);
        assertFalse(text.contains("edo@mail.kg"), "no readable email in the backup file");
        assertFalse(text.contains("School yard"), "no readable location in the backup file");
        assertTrue(text.contains("v1:"), "the encrypted values are copied as they are");
    }

    private Path backup() {
        return folder.resolve("my backup.db");
    }

    @Test void backupReplacesAnOldFileWithTheSameName() throws Exception {
        Files.writeString(backup(), "old");
        service.backup(backup());
        service.restore(backup()); // it is a real backup now
    }

    @Test void wrongFilesChangeNothing() throws Exception {
        service.addMember("Edo", "edo@mail.kg");
        Path text = folder.resolve("notes.txt");
        Files.writeString(text, "hello, this is not a database at all");
        DataException notDb = assertThrows(DataException.class, () -> service.restore(text));
        assertTrue(notDb.getMessage().contains("not a SQLite database"), notDb.getMessage());

        Path otherDb = folder.resolve("other.db");
        try (var c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + otherDb); var st = c.createStatement()) {
            st.execute("CREATE TABLE notes (x TEXT)");
        }
        DataException other = assertThrows(DataException.class, () -> service.restore(otherDb));
        assertTrue(other.getMessage().contains("another version"), other.getMessage());

        assertEquals(1, service.members().size(), "the database was not touched");
        assertThrows(ValidationException.class, () -> service.restore(folder.resolve("missing.db")));
        assertThrows(ValidationException.class, () -> service.restore(null));
        assertThrows(ValidationException.class, () -> service.backup(null));
        assertThrows(ValidationException.class, () -> service.backup(dao.getFile()), "not over the database itself");
        assertThrows(ValidationException.class, () -> service.restore(dao.getFile()));
    }

    @Test void backupWithoutAccountIsRefused() throws Exception {
        GardenDAO empty = new GardenDAO(folder.resolve("empty.db"));
        empty.createTables();
        Path noAccount = folder.resolve("no-account.db");
        empty.backupTo(noAccount);
        DataException e = assertThrows(DataException.class, () -> service.restore(noAccount));
        assertTrue(e.getMessage().contains("no account"), e.getMessage());
    }
}
