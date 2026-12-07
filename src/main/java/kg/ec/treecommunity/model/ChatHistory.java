package kg.ec.treecommunity.model;

import java.util.List;
import kg.ec.treecommunity.db.ChatDao;

/**
 * Chat history of one profile (business layer): every message is saved, and when you meet
 * the same friend again the last messages are shown. Stored by {@link ChatDao}.
 */
public final class ChatHistory {

    /** Longest message, the same limit as the network protocol (LanRoom). */
    public static final int MAX_LENGTH = 500;
    /** How many old messages are shown when the garden opens. */
    public static final int SHOW_LAST = 50;

    private final ChatDao dao;
    private final int profileId;

    public ChatHistory(ChatDao dao, int profileId) {
        this.dao = dao;
        this.profileId = profileId;
    }

    /**
     * Checks a message before it is sent; returns it without spaces around it.
     *
     * @throws IllegalArgumentException with a message for the user
     */
    public static String validate(String text) {
        String clean = text == null ? "" : text.strip();
        if (clean.isEmpty()) throw new IllegalArgumentException("Type a message first.");
        if (clean.length() > MAX_LENGTH) {
            throw new IllegalArgumentException("The message is too long: " + clean.length() + " of " + MAX_LENGTH + " characters.");
        }
        return clean;
    }

    /** Saves a message to or from {@code friend}. mine = true when this profile wrote it. */
    public void add(String friend, String author, String text, boolean mine) {
        dao.add(profileId, Profiles.key(friend), new ChatDao.Row(author, mine, validate(text), System.currentTimeMillis()));
    }

    /** The last messages with this friend, oldest first. */
    public List<ChatDao.Row> recent(String friend) {
        return dao.recent(profileId, Profiles.key(friend), SHOW_LAST);
    }

    public int clear(String friend) {
        return dao.clear(profileId, Profiles.key(friend));
    }
}
