package kg.ec.treecommunity.model;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Properties;

/**
 * "Recent friends" for one profile: who you played with, their IP, port and room code,
 * so you can join them again with one click. Keeps the 8 most recent friends.
 */
public final class Contacts {

    /** code may be empty when we don't know the friend's room code (they joined us). */
    public record Contact(String name, String address, int port, String code, String color, long lastSeen) {
        public boolean hasCode() {
            return code != null && code.matches("[0-9]{4}");
        }
    }

    public static final int MAX = 8;

    private final Path file;
    private final List<Contact> list = new ArrayList<>();

    public Contacts(String profileName) {
        this(Profiles.DATA_DIR, profileName);
    }

    public Contacts(Path dataDir, String profileName) {
        this.file = dataDir.resolve("contacts-" + Profiles.fileKey(profileName) + ".properties");
        load();
    }

    /** Most recent first. */
    public synchronized List<Contact> all() {
        return List.copyOf(list);
    }

    /**
     * Adds or updates a friend. If we already know their code and the new one is empty,
     * the old code is kept.
     */
    public synchronized void remember(String name, String address, int port, String code, String color) {
        Contact old = find(name);
        String keepCode = (code == null || code.isBlank()) && old != null ? old.code() : (code == null ? "" : code);
        int keepPort = port > 0 ? port : (old != null ? old.port() : 4545);
        list.removeIf(c -> c.name().equalsIgnoreCase(name));
        list.add(0, new Contact(name, address, keepPort, keepCode,
                Profiles.isColor(color) ? color : "#7e57c2", System.currentTimeMillis()));
        while (list.size() > MAX) list.remove(list.size() - 1);
        save();
    }

    public synchronized void forget(String name) {
        list.removeIf(c -> c.name().equalsIgnoreCase(name));
        save();
    }

    private Contact find(String name) {
        for (Contact c : list) if (c.name().equalsIgnoreCase(name)) return c;
        return null;
    }

    /** "just now", "5 min ago", "3 h ago", "2 days ago". */
    public static String ago(long millis) {
        long minutes = (System.currentTimeMillis() - millis) / 60000;
        if (minutes < 1) return "just now";
        if (minutes < 60) return minutes + " min ago";
        long hours = minutes / 60;
        if (hours < 24) return hours + " h ago";
        long days = hours / 24;
        return days == 1 ? "yesterday" : days + " days ago";
    }

    private void load() {
        if (!Files.exists(file)) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file)) {
            p.load(r);
            for (int i = 0; i < MAX; i++) {
                String name = p.getProperty(i + ".name");
                if (name == null) continue;
                list.add(new Contact(name,
                        p.getProperty(i + ".address", "127.0.0.1"),
                        Integer.parseInt(p.getProperty(i + ".port", "4545")),
                        p.getProperty(i + ".code", ""),
                        p.getProperty(i + ".color", "#7e57c2"),
                        Long.parseLong(p.getProperty(i + ".lastSeen", "0"))));
            }
            list.sort(Comparator.comparingLong(Contact::lastSeen).reversed());
        } catch (IOException | NumberFormatException ignored) {
        }
    }

    private void save() {
        Properties p = new Properties();
        for (int i = 0; i < list.size(); i++) {
            Contact c = list.get(i);
            p.setProperty(i + ".name", c.name());
            p.setProperty(i + ".address", c.address());
            p.setProperty(i + ".port", String.valueOf(c.port()));
            p.setProperty(i + ".code", c.code());
            p.setProperty(i + ".color", c.color());
            p.setProperty(i + ".lastSeen", String.valueOf(c.lastSeen()));
        }
        try {
            Files.createDirectories(file.getParent());
            try (Writer w = Files.newBufferedWriter(file)) {
                p.store(w, "Tree Community recent friends");
            }
        } catch (IOException ignored) {
        }
    }
}
