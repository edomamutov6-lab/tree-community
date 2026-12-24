package kg.ecla.garden.community;

import java.io.*;
import java.net.*;
import java.security.SecureRandom;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * A two-person room on the local Wi-Fi. The host creates it and gets a 4-digit code;
 * the guest joins with the host's IP, port and code. No internet is needed.
 *
 * Events: chat, watering, tree state (health + streak), call signals,
 * tic-tac-toe moves/resets, rock-paper-scissors choices and moves of the other games
 * (Connect Four, Dots and Boxes, Memory) as one generic "game" event.
 */
public final class LanRoom implements AutoCloseable {
    private static final String PROTOCOL = "TREE-7";
    private static final int TIMEOUT = 3500;
    private static final int TEXT_LIMIT = 500;
    private static final int CHAT = 1, WATER = 2, STATE = 3, CALL = 4, MOVE = 5, RESET = 6, RPS = 7, GAME = 8;
    /** Call signals: ring the friend, pick up, refuse, hang up (or cancel). */
    public static final int CALL_REQUEST = 1, CALL_ACCEPT = 2, CALL_DECLINE = 3, CALL_END = 4;
    /** Rock-paper-scissors: 0 = new round, 1 = rock, 2 = paper, 3 = scissors. */
    /** What was watered: your own flower, or the shared tree. */
    public static final int WATER_FLOWER = 1, WATER_TREE = 2;
    public static final int RPS_NEW_ROUND = 0, ROCK = 1, PAPER = 2, SCISSORS = 3;
    /** Games that use the generic game event. */
    public static final int GAME_CONNECT_FOUR = 1, GAME_DOTS = 2, GAME_MEMORY = 3, GAME_TIC_TAC_TOE = 4, GAME_RPS = 5;
    /** Game actions: a move (value = column / line / card), a new game (value = seed), or "please deal" (value unused). */
    public static final int GAME_MOVE = 1, GAME_NEW = 2, GAME_SYNC = 3;
    private static final String DEFAULT_COLOR = "#7e57c2";
    private final String name;
    private final String color;
    private final Listener listener;
    private final ServerSocket server;
    private final String code;
    private final AtomicBoolean closed = new AtomicBoolean();
    private volatile Peer peer;

    public interface Listener {
        default void onPeer(String name) {}
        default void onLeft(String name) {}
        default void onChat(String name, String text) {}
        /** target is WATER_FLOWER (their own flower) or WATER_TREE (the shared tree). */
        default void onWater(String name, int target) {}
        /** The host's garden: tree health 0..100, days-in-a-row streak, and both flowers 0..100. */
        default void onState(double health, int streak, double hostFlower, double guestFlower) {}
        /** signal is one of CALL_REQUEST, CALL_ACCEPT, CALL_DECLINE, CALL_END. */
        default void onCall(String name, int signal) {}
        /** Tic-tac-toe: the other player put their symbol in cell 0..8. */
        default void onMove(String name, int cell) {}
        default void onReset(String name) {}
        /** Rock-paper-scissors: see RPS_NEW_ROUND, ROCK, PAPER, SCISSORS. */
        default void onRps(String name, int choice) {}
        /** Connect Four, Dots and Boxes or Memory: game is GAME_*, action is GAME_MOVE / GAME_NEW / GAME_SYNC. */
        default void onGame(String name, int game, int action, long value) {}
        default void onError(String message) {}
    }

    private interface Body {
        void write(DataOutputStream out) throws IOException;
    }

    private LanRoom(String name, String color, Listener listener, ServerSocket server, String code) {
        this.name = validateName(name);
        this.color = validColor(color);
        this.listener = Objects.requireNonNull(listener);
        this.server = server;
        this.code = code;
    }

    /**
     * Opens a room. roomCode is the 4-digit code friends must enter; pass null for a random one.
     * color is this person's flower color, e.g. "#e91e63".
     */
    public static LanRoom host(String name, String color, int port, String roomCode, Listener listener) throws IOException {
        validateName(name);
        Objects.requireNonNull(listener);
        String code = roomCode != null && roomCode.matches("[0-9]{4}") ? roomCode
                : "%04d".formatted(new SecureRandom().nextInt(10000));
        ServerSocket server = new ServerSocket(port);
        LanRoom room = new LanRoom(name, color, listener, server, code);
        background("tree-accept", room::acceptLoop);
        return room;
    }

    public static LanRoom join(String address, int port, String name, String color, String code, Listener listener) throws IOException {
        validateName(name);
        Objects.requireNonNull(listener);
        if (code == null || !code.matches("[0-9]{4}")) throw new IllegalArgumentException("Use a four-digit room code.");
        LanRoom room = new LanRoom(name, color, listener, null, null);
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(address.strip(), port), TIMEOUT);
            socket.setSoTimeout(TIMEOUT);
            DataInputStream in = new DataInputStream(socket.getInputStream());
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            out.writeUTF(PROTOCOL);
            out.writeUTF(code);
            out.writeUTF(room.name);
            out.writeUTF(room.color);
            out.flush();
            if (!in.readBoolean()) throw new IOException(in.readUTF());
            String hostName = validateName(in.readUTF());
            String hostColor = validColor(in.readUTF());
            socket.setSoTimeout(0);
            Peer joined = new Peer(socket, in, out, hostName, hostColor);
            room.peer = joined;
            room.startReader(joined);
            return room;
        } catch (IOException | RuntimeException e) {
            closeSocket(socket);
            throw e;
        }
    }

    public int port() { return server == null ? -1 : server.getLocalPort(); }
    public String code() { return code; }
    public boolean isHost() { return server != null; }
    public String peerName() { Peer current = peer; return current == null ? null : current.name; }
    /** The other person's flower color, e.g. "#7e57c2" (null when nobody is connected). */
    public String peerColor() { Peer current = peer; return current == null ? null : current.color; }
    /** Address of the other person, used for the voice call. */
    public InetAddress peerAddress() { Peer current = peer; return current == null ? null : current.socket.getInetAddress(); }

    public void sendChat(String value) throws IOException {
        String text = Objects.requireNonNull(value).strip();
        if (text.isEmpty() || text.length() > TEXT_LIMIT) throw new IllegalArgumentException("Use 1 to 500 characters.");
        requirePeer().send(CHAT, out -> out.writeUTF(text));
    }
    public void water(int target) throws IOException {
        if (target != WATER_FLOWER && target != WATER_TREE) throw new IllegalArgumentException("Unknown water target.");
        requirePeer().send(WATER, out -> out.writeByte(target));
    }
    public void sendState(double health, int streak, double hostFlower, double guestFlower) throws IOException {
        requirePeer().send(STATE, out -> {
            out.writeDouble(health);
            out.writeInt(streak);
            out.writeDouble(hostFlower);
            out.writeDouble(guestFlower);
        });
    }
    public void sendCall(int signal) throws IOException {
        if (signal < CALL_REQUEST || signal > CALL_END) throw new IllegalArgumentException("Unknown call signal.");
        requirePeer().send(CALL, out -> out.writeByte(signal));
    }
    public void sendMove(int cell) throws IOException {
        if (cell < 0 || cell > 8) throw new IllegalArgumentException("Cell must be 0..8.");
        requirePeer().send(MOVE, out -> out.writeByte(cell));
    }
    public void sendReset() throws IOException { requirePeer().send(RESET, out -> {}); }
    public void sendRps(int choice) throws IOException {
        if (choice < RPS_NEW_ROUND || choice > SCISSORS) throw new IllegalArgumentException("Unknown choice.");
        requirePeer().send(RPS, out -> out.writeByte(choice));
    }

    public void sendGame(int game, int action, long value) throws IOException {
        if (game < GAME_CONNECT_FOUR || game > GAME_RPS) throw new IllegalArgumentException("Unknown game.");
        if (action < GAME_MOVE || action > GAME_SYNC) throw new IllegalArgumentException("Unknown game action.");
        requirePeer().send(GAME, out -> {
            out.writeByte(game);
            out.writeByte(action);
            out.writeLong(value);
        });
    }

    private Peer requirePeer() throws IOException {
        Peer current = peer;
        if (closed.get() || current == null) throw new IOException("No participant is connected yet.");
        return current;
    }

    private void acceptLoop() {
        while (!closed.get()) {
            try {
                Socket socket = server.accept();
                acceptOne(socket);
            } catch (IOException e) {
                if (!closed.get()) listener.onError(e.getMessage());
                break;
            }
        }
    }

    private void acceptOne(Socket socket) {
        boolean keep = false;
        try {
            socket.setSoTimeout(TIMEOUT);
            DataInputStream in = new DataInputStream(socket.getInputStream());
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            String version = in.readUTF();
            String entered = in.readUTF();
            String guest = validateName(in.readUTF());
            String guestColor = validColor(in.readUTF());
            synchronized (this) {
                if (closed.get()) return;
                String error = !PROTOCOL.equals(version) ? "App versions do not match."
                    : !code.equals(entered) ? "Incorrect room code."
                    : peer != null ? "This room already has two participants." : null;
                out.writeBoolean(error == null);
                out.writeUTF(error == null ? name : error);
                if (error == null) out.writeUTF(color);
                out.flush();
                if (error != null) return;
                socket.setSoTimeout(0);
                Peer accepted = new Peer(socket, in, out, guest, guestColor);
                peer = accepted;
                keep = true;
                listener.onPeer(guest);
                startReader(accepted);
            }
        } catch (IOException | IllegalArgumentException ignored) {
            // An incomplete handshake does not stop the host.
        } finally {
            if (!keep) closeSocket(socket);
        }
    }

    private void startReader(Peer connection) {
        background("tree-receive", () -> {
            try {
                while (!closed.get()) {
                    int type = connection.in.readUnsignedByte();
                    switch (type) {
                        case CHAT -> {
                            String text = connection.in.readUTF();
                            if (text.isBlank() || text.length() > TEXT_LIMIT) throw new IOException("Invalid chat message.");
                            listener.onChat(connection.name, text);
                        }
                        case WATER -> {
                            int target = connection.in.readUnsignedByte();
                            if (target != WATER_FLOWER && target != WATER_TREE) throw new IOException("Invalid water target.");
                            listener.onWater(connection.name, target);
                        }
                        case STATE -> {
                            double health = connection.in.readDouble();
                            int streak = connection.in.readInt();
                            double hostFlower = connection.in.readDouble();
                            double guestFlower = connection.in.readDouble();
                            if (!Double.isFinite(health) || !Double.isFinite(hostFlower) || !Double.isFinite(guestFlower) || streak < 0)
                                throw new IOException("Invalid tree state.");
                            listener.onState(clamp100(health), streak, clamp100(hostFlower), clamp100(guestFlower));
                        }
                        case CALL -> {
                            int signal = connection.in.readUnsignedByte();
                            if (signal < CALL_REQUEST || signal > CALL_END) throw new IOException("Invalid call signal.");
                            listener.onCall(connection.name, signal);
                        }
                        case MOVE -> {
                            int cell = connection.in.readUnsignedByte();
                            if (cell > 8) throw new IOException("Invalid game move.");
                            listener.onMove(connection.name, cell);
                        }
                        case RESET -> listener.onReset(connection.name);
                        case RPS -> {
                            int choice = connection.in.readUnsignedByte();
                            if (choice > SCISSORS) throw new IOException("Invalid game choice.");
                            listener.onRps(connection.name, choice);
                        }
                        case GAME -> {
                            int game = connection.in.readUnsignedByte();
                            int action = connection.in.readUnsignedByte();
                            long value = connection.in.readLong();
                            if (game < GAME_CONNECT_FOUR || game > GAME_RPS || action < GAME_MOVE || action > GAME_SYNC)
                                throw new IOException("Invalid game event.");
                            listener.onGame(connection.name, game, action, value);
                        }
                        default -> throw new IOException("Unrecognized room event.");
                    }
                }
            } catch (EOFException | SocketException ignored) {
                // Normal remote departure.
            } catch (IOException e) {
                if (!closed.get()) listener.onError(e.getMessage());
            } finally {
                synchronized (this) {
                    if (peer == connection) peer = null;
                }
                closeSocket(connection.socket);
                if (!closed.get()) listener.onLeft(connection.name);
            }
        });
    }

    @Override public synchronized void close() {
        if (!closed.compareAndSet(false, true)) return;
        Peer old = peer;
        peer = null;
        if (old != null) closeSocket(old.socket);
        if (server != null) {
            try { server.close(); } catch (IOException ignored) {}
        }
    }

    private static String validateName(String name) {
        String trimmed = Objects.requireNonNull(name).strip();
        if (trimmed.isEmpty() || trimmed.length() > 30) throw new IllegalArgumentException("Use a display name of 1 to 30 characters.");
        return trimmed;
    }
    private static String validColor(String c) {
        return c != null && c.matches("#[0-9a-fA-F]{6}") ? c.toLowerCase() : DEFAULT_COLOR;
    }
    private static double clamp100(double v) { return Math.max(0, Math.min(100, v)); }
    private static void closeSocket(Socket socket) {
        try { socket.close(); } catch (IOException ignored) {}
    }
    private static void background(String name, Runnable action) {
        Thread worker = new Thread(action, name);
        worker.setDaemon(true);
        worker.start();
    }
    private record Peer(Socket socket, DataInputStream in, DataOutputStream out, String name, String color) {
        synchronized void send(int type, Body body) throws IOException {
            out.writeByte(type);
            body.write(out);
            out.flush();
        }
    }
}
