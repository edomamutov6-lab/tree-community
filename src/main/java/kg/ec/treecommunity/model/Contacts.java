package kg.ec.treecommunity.model;

import java.util.List;
import kg.ec.treecommunity.db.ContactDao;

/**
 * "Recent friends" for one profile (business layer): who you played with, their IP, port and room code,
 * so you can join them again with one click. Keeps the 8 most recent friends.
 * The list is stored in the contacts table by {@link ContactDao}.
 */
public final class Contacts {

    /** code may be empty when we don't know the friend's room code (they joined us). */
    public record Contact(String name, String address, int port, String code, String color, long lastSeen) {
        public boolean hasCode() {
            return code != null && code.matches("[0-9]{4}");
        }
    }

    public static final int MAX = 8;
    public static final int DEFAULT_PORT = 4545;
    private static final String DEFAULT_COLOR = "#7e57c2";

    private final ContactDao dao;
    private final int profileId;

    public Contacts(ContactDao dao, int profileId) {
        this.dao = dao;
        this.profileId = profileId;
    }

    /** Most recent first. */
    public List<Contact> all() {
        return dao.findByProfile(profileId).stream()
                .map(r -> new Contact(r.name(), r.address(), r.port(), r.code(), r.color(), r.lastSeen()))
                .toList();
    }

    /**
     * Adds or updates a friend. If we already know their code and the new one is empty,
     * the old code is kept; port 0 means "keep the old port" (or 4545 for a new friend).
     */
    public void remember(String name, String address, int port, String code, String color) {
        List<Contact> current = all();
        Contact old = current.stream().filter(c -> c.name().equalsIgnoreCase(name)).findFirst().orElse(null);
        // newest friend must be on top even if two friends are saved within the same millisecond
        long now = Math.max(System.currentTimeMillis(), current.isEmpty() ? 0 : current.get(0).lastSeen() + 1);
        String keepCode = (code == null || code.isBlank()) && old != null ? old.code() : (code == null ? "" : code.strip());
        if (!keepCode.isEmpty() && !keepCode.matches("[0-9]{4}")) keepCode = "";
        int keepPort = port > 0 && port <= 65535 ? port : (old != null ? old.port() : DEFAULT_PORT);
        dao.save(profileId, new ContactDao.Row(name, address, keepPort, keepCode,
                Profiles.isColor(color) ? color.toLowerCase() : DEFAULT_COLOR, now), MAX);
    }

    public void forget(String name) {
        dao.delete(profileId, name);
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
}
