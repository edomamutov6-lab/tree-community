package kg.ecla.garden.community;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;

/** Two rooms on this computer (127.0.0.1): what one side sends, the other side gets. */
class LanRoomTest {

    private static LanRoom.Listener capture(BlockingQueue<String> q) {
        return new LanRoom.Listener() {
            @Override public void onPeer(String name) { q.add("join " + name); }
            @Override public void onLeft(String name) { q.add("left " + name); }
            @Override public void onChat(String name, String text) { q.add(name + ": " + text); }
            @Override public void onCall(String name, int signal) { q.add("call " + name + " " + signal); }
            @Override public void onGame(String name, int game, int action, long value) { q.add("game " + game + " " + action + " " + value); }
        };
    }

    private static void expect(BlockingQueue<String> q, String line) throws InterruptedException {
        assertEquals(line, q.poll(5, TimeUnit.SECONDS));
    }

    @Test void chatCallAndGameMovesArrive() throws Exception {
        BlockingQueue<String> a = new LinkedBlockingQueue<>();
        BlockingQueue<String> b = new LinkedBlockingQueue<>();
        try (LanRoom host = LanRoom.host("edo", "#2e7d32", 0, "4321", capture(a));
             LanRoom guest = LanRoom.join("127.0.0.1", host.port(), "aigerim", "#2e7d32", "4321", capture(b))) {
            expect(a, "join aigerim");
            assertEquals("edo", guest.peerName());
            guest.sendChat("Hi Edo, yes!");
            expect(a, "aigerim: Hi Edo, yes!");
            host.sendChat("Connect Four?");
            expect(b, "edo: Connect Four?");
            host.sendCall(LanRoom.CALL_REQUEST);
            expect(b, "call edo " + LanRoom.CALL_REQUEST);
            guest.sendCall(LanRoom.CALL_ACCEPT);
            expect(a, "call aigerim " + LanRoom.CALL_ACCEPT);
            host.sendGame(LanRoom.GAME_TIC_TAC_TOE, LanRoom.GAME_MOVE, 4);
            expect(b, "game 4 1 4");
            guest.sendGame(LanRoom.GAME_RPS, LanRoom.GAME_MOVE, 2);
            expect(a, "game 5 1 2");
            guest.close();
            expect(a, "left aigerim");
        }
    }

    @Test void wrongCodeIsRefused() throws Exception {
        try (LanRoom host = LanRoom.host("edo", "#2e7d32", 0, "4321", capture(new LinkedBlockingQueue<>()))) {
            IOException e = assertThrows(IOException.class,
                    () -> LanRoom.join("127.0.0.1", host.port(), "aigerim", "#2e7d32", "1111", capture(new LinkedBlockingQueue<>())));
            assertTrue(e.getMessage().contains("Incorrect room code"), e.getMessage());
        }
    }

    @Test void codeMustHaveFourDigitsAndMessagesHaveALimit() throws Exception {
        assertThrows(IllegalArgumentException.class,
                () -> LanRoom.join("127.0.0.1", 5555, "aigerim", "#2e7d32", "12", capture(new LinkedBlockingQueue<>())));
        BlockingQueue<String> a = new LinkedBlockingQueue<>();
        try (LanRoom host = LanRoom.host("edo", "#2e7d32", 0, null, capture(a));
             LanRoom guest = LanRoom.join("127.0.0.1", host.port(), "aigerim", "#2e7d32", host.code(), capture(new LinkedBlockingQueue<>()))) {
            assertTrue(host.code().matches("[0-9]{4}"), "a random code has four digits");
            expect(a, "join aigerim");
            assertThrows(IllegalArgumentException.class, () -> guest.sendChat("x".repeat(501)));
            assertThrows(IllegalArgumentException.class, () -> guest.sendGame(99, LanRoom.GAME_MOVE, 0));
        }
    }
}
