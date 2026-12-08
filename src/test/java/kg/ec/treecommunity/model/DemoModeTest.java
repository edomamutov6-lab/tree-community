package kg.ec.treecommunity.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import kg.ec.treecommunity.db.ProfileDao;
import kg.ec.treecommunity.db.TestDb;
import org.junit.jupiter.api.Test;

/** Demo mode: command-line switch and the ready-made profiles. */
class DemoModeTest {

    @Test void readsTheCommandLine() {
        assertEquals(DemoMode.HOST, DemoMode.fromArgs(List.of("--demo=host")));
        assertEquals(DemoMode.HOST, DemoMode.fromArgs(List.of("--demo")));
        assertEquals(DemoMode.GUEST, DemoMode.fromArgs(List.of("x", "--DEMO=Guest")));
        assertNull(DemoMode.fromArgs(List.of()));
        assertNull(DemoMode.fromArgs(List.of("--demo=other")));
    }

    @Test void profilesAreCreatedOnceAndReused() {
        Profiles profiles = new Profiles(new ProfileDao(TestDb.fresh()));
        // the guest window may start first: it creates the host profile too, to learn its room code
        Profiles.Profile hostSeenByGuest = DemoMode.hostProfile(profiles);
        Profiles.Profile guest = DemoMode.GUEST.signIn(profiles);
        Profiles.Profile host = DemoMode.HOST.signIn(profiles);
        assertEquals(hostSeenByGuest, host);
        assertEquals("Demo Edo", host.name());
        assertEquals("Demo Friend", guest.name());
        assertEquals(host, DemoMode.HOST.signIn(profiles), "second start signs in to the same profile");
        // the known password also works on the normal sign-in screen
        assertEquals(guest, profiles.signIn("Demo Friend", DemoMode.PASSWORD));
    }
}
