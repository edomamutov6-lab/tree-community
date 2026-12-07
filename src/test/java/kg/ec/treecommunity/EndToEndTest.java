package kg.ec.treecommunity;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import kg.ec.treecommunity.db.ChatDao;
import kg.ec.treecommunity.db.ContactDao;
import kg.ec.treecommunity.db.Database;
import kg.ec.treecommunity.db.GameResultDao;
import kg.ec.treecommunity.db.GardenDao;
import kg.ec.treecommunity.db.ProfileDao;
import kg.ec.treecommunity.db.TestDb;
import kg.ec.treecommunity.game.TicTacToe;
import kg.ec.treecommunity.lan.LanRoom;
import kg.ec.treecommunity.model.ChatHistory;
import kg.ec.treecommunity.model.Contacts;
import kg.ec.treecommunity.model.GameStats;
import kg.ec.treecommunity.model.Profiles;
import kg.ec.treecommunity.model.TreeState;
import org.junit.jupiter.api.Test;

/**
 * End-to-end without the window: the same steps the screens do, through all layers
 * (business classes -> DAOs -> PostgreSQL, and the real LAN room on localhost).
 * Two profiles meet, chat, water the tree, play a game, then "restart" and check what was saved.
 */
class EndToEndTest {

    @Test void twoFriendsMeetChatPlayAndEverythingIsSaved() throws Exception {
        Database db = TestDb.fresh();
        Profiles profiles = new Profiles(new ProfileDao(db));

        // 1. Sign-up screen: two profiles (two windows on one computer use the same database)
        Profiles.Profile edo = profiles.create("Edo", "secret1", "#e91e63");
        Profiles.Profile ann = profiles.create("Ann", "secret2", "#26a69a");

        // 2. Edo hosts his garden, Ann joins with Edo's room code
        TreeState tree = new TreeState();
        tree.useProfile(new GardenDao(db), edo.id());
        tree.load();
        LinkedBlockingQueue<String> atEdo = new LinkedBlockingQueue<>();
        LinkedBlockingQueue<String> atAnn = new LinkedBlockingQueue<>();
        ChatHistory edoChat = new ChatHistory(new ChatDao(db), edo.id());
        ChatHistory annChat = new ChatHistory(new ChatDao(db), ann.id());

        try (LanRoom host = LanRoom.host(edo.name(), edo.flowerColor(), 0, edo.roomCode(), listener(atEdo));
             LanRoom guest = LanRoom.join("127.0.0.1", host.port(), ann.name(), ann.flowerColor(), edo.roomCode(), listener(atAnn))) {
            assertEquals("join Ann", next(atEdo));
            new Contacts(new ContactDao(db), ann.id()).remember(edo.name(), "127.0.0.1", host.port(), edo.roomCode(), edo.flowerColor());

            // 3. Chat: sent over the network and saved on both sides
            String text = ChatHistory.validate("  Hi Edo!  ");
            guest.sendChat(text);
            annChat.add("Edo", "Ann", text, true);
            assertEquals("chat Ann: Hi Edo!", next(atEdo));
            edoChat.add("Ann", "Ann", "Hi Edo!", false);

            // 4. Water the tree together; the host saves the garden
            guest.water(LanRoom.WATER_TREE);
            assertEquals("water Ann", next(atEdo));
            tree.waterTree();
            tree.save();

            // 5. Tic-tac-toe: Edo (X) wins on the top row, both sides save their result
            TicTacToe game = new TicTacToe();
            int[] moves = {0, 3, 1, 4, 2};
            for (int i = 0; i < moves.length; i++) {
                char player = i % 2 == 0 ? 'X' : 'O';
                game.play(moves[i], player);
                (player == 'X' ? host : guest).sendMove(moves[i]);
                assertEquals("move " + moves[i], next(player == 'X' ? atAnn : atEdo));
            }
            assertEquals('X', game.result());
            new GameStats(new GameResultDao(db), edo.id()).record("Tic-tac-toe", "Ann", GameStats.fromWinner(game.result(), 'X'));
            new GameStats(new GameResultDao(db), ann.id()).record("Tic-tac-toe", "Edo", GameStats.fromWinner(game.result(), 'O'));
        }

        // 6. "Restart the app": new objects, everything comes back from PostgreSQL
        Profiles restarted = new Profiles(new ProfileDao(db));
        Profiles.Profile annAgain = restarted.signIn("ann", "secret2");
        Contacts.Contact edoContact = new Contacts(new ContactDao(db), annAgain.id()).all().get(0);
        assertEquals("Edo", edoContact.name());
        assertEquals(edo.roomCode(), edoContact.code(), "Ann can rejoin Edo in one click");

        assertEquals("Hi Edo!", new ChatHistory(new ChatDao(db), edo.id()).recent("Ann").get(0).body());
        assertEquals("Hi Edo!", new ChatHistory(new ChatDao(db), annAgain.id()).recent("Edo").get(0).body());

        TreeState reloaded = new TreeState();
        reloaded.useProfile(new GardenDao(db), edo.id());
        reloaded.load();
        assertEquals(1, reloaded.getStreak());

        assertEquals("Tic-tac-toe: 1 W / 0 L / 0 D", new GameStats(new GameResultDao(db), edo.id()).summary());
        assertEquals("Tic-tac-toe: 0 W / 1 L / 0 D", new GameStats(new GameResultDao(db), annAgain.id()).summary());
    }

    private static LanRoom.Listener listener(LinkedBlockingQueue<String> q) {
        return new LanRoom.Listener() {
            public void onPeer(String name) { q.add("join " + name); }
            public void onChat(String name, String text) { q.add("chat " + name + ": " + text); }
            public void onWater(String name, int target) { q.add("water " + name); }
            public void onMove(String name, int cell) { q.add("move " + cell); }
        };
    }

    private static String next(LinkedBlockingQueue<String> q) throws InterruptedException {
        String event = q.poll(4, TimeUnit.SECONDS);
        assertNotNull(event, "nothing arrived over the network");
        return event;
    }
}
