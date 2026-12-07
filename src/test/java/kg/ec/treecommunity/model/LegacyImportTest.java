package kg.ec.treecommunity.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;
import kg.ec.treecommunity.db.ContactDao;
import kg.ec.treecommunity.db.Database;
import kg.ec.treecommunity.db.GardenDao;
import kg.ec.treecommunity.db.ProfileDao;
import kg.ec.treecommunity.db.TestDb;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/** Old files of version 0.7 are moved into PostgreSQL once, and the old password still works. */
class LegacyImportTest {

    @Test void oldFilesAreImportedOnce(@TempDir Path dir) throws Exception {
        Database db = TestDb.fresh();
        byte[] salt = new byte[16];
        String hash = Base64.getEncoder().encodeToString(Profiles.hash("secret1", salt));
        Files.writeString(dir.resolve("profiles.properties"), String.join("\n",
                "edo.name=Edo", "edo.salt=" + Base64.getEncoder().encodeToString(salt), "edo.hash=" + hash,
                "edo.color=#42a5f5", "edo.code=0815"));
        Files.writeString(dir.resolve("contacts-edo.properties"), String.join("\n",
                "0.name=Ann", "0.address=192.168.0.7", "0.port=4545", "0.code=1234", "0.color=#26a69a",
                "0.lastSeen=" + System.currentTimeMillis()));
        Files.writeString(dir.resolve("garden-edo.properties"), String.join("\n",
                "health=88", "hostFlower=60", "guestFlower=50", "streak=3", "lastWaterDay=1",
                "lastUpdate=" + System.currentTimeMillis()));

        ProfileDao profileDao = new ProfileDao(db);
        LegacyImport importer = new LegacyImport(profileDao, new ContactDao(db), new GardenDao(db));
        assertEquals(1, importer.run(dir));
        assertEquals(0, importer.run(dir), "second start: nothing to import");
        assertTrue(Files.exists(dir.resolve("profiles.properties.imported")));
        assertFalse(Files.exists(dir.resolve("profiles.properties")));

        Profiles.Profile edo = new Profiles(profileDao).signIn("Edo", "secret1");
        assertEquals("0815", edo.roomCode());
        assertEquals("#42a5f5", edo.flowerColor());
        assertEquals("1234", new Contacts(new ContactDao(db), edo.id()).all().get(0).code());
        assertEquals(88, new GardenDao(db).find(edo.id()).orElseThrow().health(), 0.5);
    }

    @Test void nothingHappensWithoutOldFiles(@TempDir Path dir) {
        Database db = TestDb.fresh();
        assertEquals(0, new LegacyImport(new ProfileDao(db), new ContactDao(db), new GardenDao(db)).run(dir));
    }
}
