package kg.ec.treecommunity.lan;

import java.io.*;
import java.net.*;
import java.security.SecureRandom;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicBoolean;

public final class LanRoom implements AutoCloseable {
    private static final String PROTOCOL = "TREE-1";
    private static final int TIMEOUT = 3500;
    private static final int TEXT_LIMIT = 500;
    private static final int CHAT = 1, WATER = 2;
    private final String name;
    private final Listener listener;
    private final ServerSocket server;
    private final String code;
    private final AtomicBoolean closed = new AtomicBoolean();
    private volatile Peer peer;

    public interface Listener {
        default void onPeer(String name) {}
        default void onLeft(String name) {}
        default void onChat(String name, String text) {}
        default void onWater(String name) {}
        default void onError(String message) {}
    }

    private LanRoom(String name, Listener listener, ServerSocket server, String code) {
        this.name = validateName(name);
        this.listener = Objects.requireNonNull(listener);
        this.server = server;
        this.code = code;
    }

    public static LanRoom host(String name, int port, Listener listener) throws IOException {
        validateName(name);
        Objects.requireNonNull(listener);
        ServerSocket server = new ServerSocket(port);
        String code = "%04d".formatted(new SecureRandom().nextInt(10000));
        LanRoom room = new LanRoom(name, listener, server, code);
        background("tree-accept", room::acceptLoop);
        return room;
    }

    public static LanRoom join(String address, int port, String name, String code, Listener listener) throws IOException {
        validateName(name);
        Objects.requireNonNull(listener);
        if (code == null || !code.matches("[0-9]{4}")) throw new IllegalArgumentException("Use a four-digit room code.");
        LanRoom room = new LanRoom(name, listener, null, null);
        Socket socket = new Socket();
        try {
            socket.connect(new InetSocketAddress(address.strip(), port), TIMEOUT);
            socket.setSoTimeout(TIMEOUT);
            DataInputStream in = new DataInputStream(socket.getInputStream());
            DataOutputStream out = new DataOutputStream(socket.getOutputStream());
            out.writeUTF(PROTOCOL);
            out.writeUTF(code);
            out.writeUTF(room.name);
            out.flush();
            if (!in.readBoolean()) throw new IOException(in.readUTF());
            String hostName = validateName(in.readUTF());
            socket.setSoTimeout(0);
            Peer joined = new Peer(socket, in, out, hostName);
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
    public String peerName() { Peer current = peer; return current == null ? null : current.name; }

    public void sendChat(String value) throws IOException {
        String text = Objects.requireNonNull(value).strip();
        if (text.isEmpty() || text.length() > TEXT_LIMIT) throw new IllegalArgumentException("Use 1 to 500 characters.");
        requirePeer().send(CHAT, text);
    }
    public void water() throws IOException { requirePeer().send(WATER, null); }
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
            synchronized (this) {
                if (closed.get()) return;
                String error = !PROTOCOL.equals(version) ? "App versions do not match."
                    : !code.equals(entered) ? "Incorrect room code."
                    : peer != null ? "This room already has two participants." : null;
                out.writeBoolean(error == null);
                out.writeUTF(error == null ? name : error);
                out.flush();
                if (error != null) return;
                socket.setSoTimeout(0);
                Peer accepted = new Peer(socket, in, out, guest);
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
                    if (type == CHAT) {
                        String text = connection.in.readUTF();
                        if (text.isBlank() || text.length() > TEXT_LIMIT) throw new IOException("Invalid chat message.");
                        listener.onChat(connection.name, text);
                    } else if (type == WATER) {
                        listener.onWater(connection.name);
                    } else {
                        throw new IOException("Unrecognized room event.");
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
    private static void closeSocket(Socket socket) {
        try { socket.close(); } catch (IOException ignored) {}
    }
    private static void background(String name, Runnable action) {
        Thread worker = new Thread(action, name);
        worker.setDaemon(true);
        worker.start();
    }
    private record Peer(Socket socket, DataInputStream in, DataOutputStream out, String name) {
        synchronized void send(int type, String value) throws IOException {
            out.writeByte(type);
            if (value != null) out.writeUTF(value);
            out.flush();
        }
    }
}
