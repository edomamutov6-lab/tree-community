package kg.ec.treecommunity.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import kg.ec.treecommunity.db.Database;
import kg.ec.treecommunity.db.GardenDao;
import kg.ec.treecommunity.db.ProfileDao;
import kg.ec.treecommunity.db.TestDb;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** The tree is saved in PostgreSQL and keeps withering while the app is closed. */
class GardenStorageTest {

    private static final long MINUTE = 60_000;

    private GardenDao gardens;
    private int edo;
    private int ann;

    @BeforeEach void setUp() {
        Database db = TestDb.fresh();
        gardens = new GardenDao(db);
        Profiles profiles = new Profiles(new ProfileDao(db));
        edo = profiles.create("Edo", "secret1", "#e91e63").id();
        ann = profiles.create("Ann", "secret1", "#26a69a").id();
    }

    @Test void newProfileGetsAFreshGarden() {
        TreeState t = new TreeState();
        t.useProfile(gardens, edo);
        t.load();
        assertEquals(70, t.getHealth(), 0.5);
        assertEquals(0, t.getStreak());
    }

    @Test void savedGardenComesBackAndWithersForTheClosedTime() {
        long now = System.currentTimeMillis();
        TreeState t = new TreeState(now - 10 * MINUTE); // last saved 10 minutes ago
        t.useProfile(gardens, edo);
        t.setHealth(90);
        t.save();

        TreeState reopened = new TreeState();
        reopened.useProfile(gardens, edo);
        reopened.load(); // 10 minutes passed: 2% per minute
        assertEquals(90 - 10 * TreeState.DECAY_PER_MINUTE, reopened.getHealth(), 0.5);
    }

    @Test void streakIsKeptAndEachProfileHasItsOwnGarden() {
        TreeState t = new TreeState();
        t.useProfile(gardens, edo);
        t.waterTree();
        t.save();
        t.save(); // saving twice updates the same row

        TreeState again = new TreeState();
        again.useProfile(gardens, edo);
        again.load();
        assertEquals(1, again.getStreak());

        TreeState annGarden = new TreeState();
        annGarden.useProfile(gardens, ann);
        annGarden.load();
        assertEquals(0, annGarden.getStreak());
    }
}
