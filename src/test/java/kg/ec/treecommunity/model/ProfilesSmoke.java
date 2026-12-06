package kg.ec.treecommunity.model;

import java.nio.file.Files;
import java.nio.file.Path;

/** Checks profiles (password, color, room code) and the recent-friends list in a temporary folder. */
public class ProfilesSmoke {
    public static void main(String[] args) throws Exception {
        Path dir = Files.createTempDirectory("tree-profiles");

        Profiles profiles = new Profiles(dir);
        Profiles.Profile edo = profiles.create("Edo", "secret1", "#E91E63");
        check(edo.roomCode().matches("[0-9]{4}"), "room code has 4 digits");
        check("#e91e63".equals(edo.flowerColor()), "color saved");
        fails(() -> profiles.create("edo", "another", "#7e57c2"), "already taken");
        fails(() -> profiles.create("Ann", "12", "#7e57c2"), "at least 4");
        fails(() -> profiles.signIn("Edo", "wrong"), "Wrong password");
        fails(() -> profiles.signIn("Nobody", "secret1"), "No profile");

        // a fresh object reads the same file: data survives a restart
        Profiles reloaded = new Profiles(dir);
        Profiles.Profile again = reloaded.signIn(" edo ", "secret1");
        check(again.name().equals("Edo") && again.roomCode().equals(edo.roomCode()), "sign in after restart");
        check(!Files.readString(dir.resolve("profiles.properties")).contains("secret1"), "password is not stored as plain text");
        Profiles.Profile blue = reloaded.changeColor(again, "#42a5f5");
        check(blue.flowerColor().equals("#42a5f5"), "color changed");

        Contacts contacts = new Contacts(dir, "Edo");
        contacts.remember("Ann", "192.168.0.7", 4545, "1234", "#26a69a");
        contacts.remember("Bob", "192.168.0.9", 4545, "", "#ff7043");
        contacts.remember("Ann", "192.168.0.8", 4545, "", "#26a69a"); // joined us: keep old code, new IP
        Contacts reread = new Contacts(dir, "Edo");
        check(reread.all().size() == 2, "two friends");
        Contacts.Contact ann = reread.all().get(0);
        check(ann.name().equals("Ann") && ann.address().equals("192.168.0.8") && ann.code().equals("1234"), "Ann updated, code kept");
        check(!reread.all().get(1).hasCode(), "Bob has no code yet");
        for (int i = 0; i < 10; i++) reread.remember("Friend" + i, "10.0.0." + i, 4545, "0000", "#e91e63");
        check(reread.all().size() == Contacts.MAX, "list limited to " + Contacts.MAX);
        reread.forget("Friend9");
        check(reread.all().stream().noneMatch(c -> c.name().equals("Friend9")), "forget works");

        System.out.println("PASS: profiles (create, sign in, wrong password, hashing, color), recent friends (remember, update, limit, forget).");
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError("Failed: " + what);
    }

    private interface Action { void run() throws Exception; }

    private static void fails(Action action, String messagePart) throws Exception {
        try {
            action.run();
        } catch (IllegalArgumentException e) {
            if (e.getMessage().contains(messagePart)) return;
            throw new AssertionError("Wrong message: " + e.getMessage());
        }
        throw new AssertionError("Should have failed: " + messagePart);
    }
}
