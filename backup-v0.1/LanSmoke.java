package kg.ec.treecommunity.lan;
import java.io.IOException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

public class LanSmoke {
    public static void main(String[] args) throws Exception {
        LinkedBlockingQueue<String> a = new LinkedBlockingQueue<>();
        LinkedBlockingQueue<String> b = new LinkedBlockingQueue<>();
        try (LanRoom host = LanRoom.host("Edo", 0, capture(a))) {
            String wrong = host.code().equals("0000") ? "9999" : "0000";
            rejects(host, wrong, "Incorrect room code.");
            try (LanRoom guest = LanRoom.join("127.0.0.1", host.port(), "Guest", host.code(), capture(b))) {
                expect(a, "join Guest");
                if (!"Edo".equals(guest.peerName())) throw new AssertionError("Host name not delivered");
                rejects(host, host.code(), "This room already has two participants.");
                guest.sendChat("Hello 🌱");
                expect(a, "Guest: Hello 🌱");
                host.sendChat("Hi!");
                expect(b, "Edo: Hi!");
                guest.water();
                expect(a, "water Guest");
                host.water();
                expect(b, "water Edo");
            }
            expect(a, "left Guest");
            try (LanRoom again = LanRoom.join("127.0.0.1", host.port(), "Guest", host.code(), capture(b))) {
                expect(a, "join Guest");
                again.sendChat("I'm back");
                expect(a, "Guest: I'm back");
            }
        }
        System.out.println("PASS: wrong code, room limit, bidirectional chat and watering, leave and rejoin.");
    }
    private static void rejects(LanRoom host, String code, String message) throws Exception {
        try (LanRoom ignored = LanRoom.join("127.0.0.1", host.port(), "Test", code, capture(new LinkedBlockingQueue<>()))) {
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
            public void onWater(String name) { q.add("water " + name); }
        };
    }
    private static void expect(LinkedBlockingQueue<String> q, String expected) throws InterruptedException {
        String actual = q.poll(4, TimeUnit.SECONDS);
        if (!expected.equals(actual)) throw new AssertionError("Expected " + expected + ", got " + actual);
    }
}
