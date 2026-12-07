package kg.ec.treecommunity.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import kg.ec.treecommunity.db.ContactDao;
import kg.ec.treecommunity.db.Database;
import kg.ec.treecommunity.db.ProfileDao;
import kg.ec.treecommunity.db.TestDb;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** "Recent friends" in PostgreSQL: remember, update, keep the code, limit of 8, forget, one list per profile. */
class ContactsTest {

    private Database db;
    private Profiles profiles;
    private Contacts contacts;

    @BeforeEach void setUp() {
        db = TestDb.fresh();
        profiles = new Profiles(new ProfileDao(db));
        contacts = new Contacts(new ContactDao(db), profiles.create("Edo", "secret1", "#e91e63").id());
    }

    @Test void rememberUpdateAndKeepCode() {
        contacts.remember("Ann", "192.168.0.7", 4545, "1234", "#26a69a");
        contacts.remember("Bob", "192.168.0.9", 4545, "", "#ff7043");
        contacts.remember("ann", "192.168.0.8", 0, "", "#26a69a"); // Ann joined us: new IP, keep code and port

        List<Contacts.Contact> all = contacts.all();
        assertEquals(2, all.size());
        Contacts.Contact ann = all.get(0);
        assertEquals("192.168.0.8", ann.address());
        assertEquals("1234", ann.code());
        assertEquals(4545, ann.port());
        assertFalse(all.get(1).hasCode(), "Bob has no code yet");
    }

    @Test void onlyTheNewestEightAreKept() {
        for (int i = 0; i < 10; i++) contacts.remember("Friend" + i, "10.0.0." + i, 4545, "0000", "#e91e63");
        List<Contacts.Contact> all = contacts.all();
        assertEquals(Contacts.MAX, all.size());
        assertEquals("Friend9", all.get(0).name());
        assertTrue(all.stream().noneMatch(c -> c.name().equals("Friend0")));
        assertEquals(Contacts.MAX, TestDb.count(db, "SELECT COUNT(*) FROM contacts"));
    }

    @Test void forgetAndSeparateListsPerProfile() {
        contacts.remember("Ann", "10.0.0.1", 4545, "1234", "#26a69a");
        Contacts other = new Contacts(new ContactDao(db), profiles.create("Ann", "secret1", "#26a69a").id());
        assertTrue(other.all().isEmpty(), "Ann's list is her own");

        contacts.forget("ANN");
        assertTrue(contacts.all().isEmpty());
    }

    @Test void badCodeOrColorIsNotStored() {
        contacts.remember("Ann", "10.0.0.1", 99999, "12x4", "not a color");
        Contacts.Contact ann = contacts.all().get(0);
        assertEquals("", ann.code());
        assertEquals(Contacts.DEFAULT_PORT, ann.port());
        assertTrue(Profiles.isColor(ann.color()));
    }
}
