package kg.ec.treecommunity.lan;
import java.io.IOException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class LanSmoke {
    public static void main(String[] args) throws Exception {
        LinkedBlockingQueue<String> a = new LinkedBlockingQueue<>();
        LinkedBlockingQueue<String> b = new LinkedBlockingQueue<>();
        try (LanRoom host = LanRoom.host("Edo", "#E91E63", 0, "4321", capture(a))) {
            if (!"4321".equals(host.code())) throw new AssertionError("Fixed room code not used");
            String wrong = host.code().equals("0000") ? "9999" : "0000";
            rejects(host, wrong, "Incorrect room code.");
            try (LanRoom guest = LanRoom.join("127.0.0.1", host.port(), "Guest", "#42a5f5", host.code(), capture(b))) {
                expect(a, "join Guest");
                if (!"Edo".equals(guest.peerName())) throw new AssertionError("Host name not delivered");
                if (!"#e91e63".equals(guest.peerColor())) throw new AssertionError("Host color not delivered: " + guest.peerColor());
                if (!"#42a5f5".equals(host.peerColor())) throw new AssertionError("Guest color not delivered: " + host.peerColor());
                rejects(host, host.code(), "This room already has two participants.");
                guest.sendChat("Hello 🌱");
                expect(a, "Guest: Hello 🌱");
                host.sendChat("Hi!");
                expect(b, "Edo: Hi!");
                guest.water(LanRoom.WATER_FLOWER);
                expect(a, "water Guest 1");
                host.water(LanRoom.WATER_TREE);
                expect(b, "water Edo 2");
                host.sendState(72.5, 3, 40.0, 90.0);
                expect(b, "state 72.5 3 40.0 90.0");
                guest.sendCall(LanRoom.CALL_REQUEST);
                expect(a, "call Guest 1");
                host.sendCall(LanRoom.CALL_ACCEPT);
                expect(b, "call Edo 2");
                host.sendCall(LanRoom.CALL_END);
                expect(b, "call Edo 4");
                host.sendMove(4);
                expect(b, "move Edo 4");
                guest.sendReset();
                expect(a, "reset Guest");
                guest.sendRps(LanRoom.PAPER);
                expect(a, "rps Guest 2");
                host.sendRps(LanRoom.RPS_NEW_ROUND);
                expect(b, "rps Edo 0");
                guest.sendGame(LanRoom.GAME_MEMORY, LanRoom.GAME_SYNC, 0);
                expect(a, "game Guest 3 3 0");
                host.sendGame(LanRoom.GAME_MEMORY, LanRoom.GAME_NEW, 123456789012L);
                expect(b, "game Edo 3 2 123456789012");
                host.sendGame(LanRoom.GAME_CONNECT_FOUR, LanRoom.GAME_MOVE, 3);
                expect(b, "game Edo 1 1 3");
                guest.sendGame(LanRoom.GAME_DOTS, LanRoom.GAME_MOVE, 17);
                expect(a, "game Guest 2 1 17");
            }
            expect(a, "left Guest");
            try (LanRoom again = LanRoom.join("127.0.0.1", host.port(), "Guest", "#42a5f5", host.code(), capture(b))) {
                expect(a, "join Guest");
                again.sendChat("I'm back");
                expect(a, "Guest: I'm back");
            }
        }
        System.out.println("PASS: wrong code, room limit, chat, watering, tree state, call signals, all five games, flower colors, fixed room code, leave and rejoin.");
    }
    private static void rejects(LanRoom host, String code, String message) throws Exception {
        try (LanRoom ignored = LanRoom.join("127.0.0.1", host.port(), "Test", "#ffffff", code, capture(new LinkedBlockingQueue<>()))) {
            throw new AssertionError("Join should have been rejected");
        } catch (IOException e) {
            if (!message.equals(e.getMessage())) throw e;
        }
    }
    private static LanRoom.Listener capture(LinkedBlockingQueue<String> q) {
        return new LanRoom.Listener() {
            public void onPeer(String name) { q.add("join " + name); }
            public void onLeft(String name) { q.add("left " + name); }
            public void onChat(String name, String text) { q.add(name + ": " + text); }
            public void onWater(String name, int target) { q.add("water " + name + " " + target); }
            public void onState(double health, int streak, double hostFlower, double guestFlower) { q.add("state " + health + " " + streak + " " + hostFlower + " " + guestFlower); }
            public void onCall(String name, int signal) { q.add("call " + name + " " + signal); }
            public void onMove(String name, int cell) { q.add("move " + name + " " + cell); }
            public void onReset(String name) { q.add("reset " + name); }
            public void onRps(String name, int choice) { q.add("rps " + name + " " + choice); }
            public void onGame(String name, int game, int action, long value) { q.add("game " + name + " " + game + " " + action + " " + value); }
        };
    }
    private static void expect(LinkedBlockingQueue<String> q, String expected) throws InterruptedException {
        String actual = q.poll(4, TimeUnit.SECONDS);
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
