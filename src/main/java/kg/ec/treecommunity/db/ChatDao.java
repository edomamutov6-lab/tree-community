package kg.ec.treecommunity.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Data access for the {@code chat_messages} table. */
public class ChatDao {

    /** One message. sentAt is in milliseconds since 1970. */
    public record Row(String author, boolean mine, String body, long sentAt) {}

    private final Database db;

    public ChatDao(Database db) {
        this.db = db;
    }

    public void add(int profileId, String friendKey, Row m) {
        String sql = "INSERT INTO chat_messages (profile_id, friend_key, author, mine, body, sent_at) VALUES (?, ?, ?, ?, ?, ?)";
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, profileId);
            ps.setString(2, friendKey);
            ps.setString(3, m.author());
            ps.setBoolean(4, m.mine());
            ps.setString(5, m.body());
            ps.setTimestamp(6, new Timestamp(m.sentAt()));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw DataAccessException.of("save the message", e);
        }
    }

    /** The last {@code limit} messages with this friend, oldest first (ready to show top to bottom). */
    public List<Row> recent(int profileId, String friendKey, int limit) {
        String sql = "SELECT author, mine, body, sent_at FROM chat_messages "
                + "WHERE profile_id = ? AND friend_key = ? ORDER BY sent_at DESC, id DESC LIMIT ?";
        List<Row> rows = new ArrayList<>();
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, profileId);
            ps.setString(2, friendKey);
            ps.setInt(3, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new Row(rs.getString(1), rs.getBoolean(2), rs.getString(3), rs.getTimestamp(4).getTime()));
                }
            }
        } catch (SQLException e) {
            throw DataAccessException.of("load the chat", e);
        }
        Collections.reverse(rows);
        return rows;
    }

    /** Deletes the chat with one friend ("Clear history" button). Returns how many messages were deleted. */
    public int clear(int profileId, String friendKey) {
        try (Connection c = db.connect();
             PreparedStatement ps = c.prepareStatement("DELETE FROM chat_messages WHERE profile_id = ? AND friend_key = ?")) {
            ps.setInt(1, profileId);
            ps.setString(2, friendKey);
            return ps.executeUpdate();
        } catch (SQLException e) {
            throw DataAccessException.of("clear the chat", e);
        }
    }
}
