package kg.ec.treecommunity.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Data access for the {@code contacts} table ("Recent friends" of a profile). */
public class ContactDao {

    /** One friend row. lastSeen is in milliseconds since 1970. */
    public record Row(String name, String address, int port, String code, String color, long lastSeen) {}

    private final Database db;

    public ContactDao(Database db) {
        this.db = db;
    }

    /** Friends of a profile, most recent first. */
    public List<Row> findByProfile(int profileId) {
        String sql = "SELECT friend_name, address, port, room_code, flower_color, last_seen "
                + "FROM contacts WHERE profile_id = ? ORDER BY last_seen DESC, id DESC";
        List<Row> rows = new ArrayList<>();
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, profileId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    rows.add(new Row(rs.getString(1), rs.getString(2), rs.getInt(3), rs.getString(4),
                            rs.getString(5), rs.getTimestamp(6).getTime()));
                }
            }
        } catch (SQLException e) {
            throw DataAccessException.of("read recent friends", e);
        }
        return rows;
    }

    /**
     * Adds the friend or updates the existing row (one row per friend name), then keeps only
     * the {@code keep} most recent friends. Both steps run in one transaction.
     */
    public void save(int profileId, Row r, int keep) {
        String upsert = "INSERT INTO contacts (profile_id, friend_name, friend_key, address, port, room_code, flower_color, last_seen) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) "
                + "ON CONFLICT (profile_id, friend_key) DO UPDATE SET friend_name = EXCLUDED.friend_name, "
                + "address = EXCLUDED.address, port = EXCLUDED.port, room_code = EXCLUDED.room_code, "
                + "flower_color = EXCLUDED.flower_color, last_seen = EXCLUDED.last_seen";
        String trim = "DELETE FROM contacts WHERE profile_id = ? AND id NOT IN "
                + "(SELECT id FROM contacts WHERE profile_id = ? ORDER BY last_seen DESC, id DESC LIMIT ?)";
        try (Connection c = db.connect()) {
            c.setAutoCommit(false);
            try (PreparedStatement ps = c.prepareStatement(upsert); PreparedStatement del = c.prepareStatement(trim)) {
                ps.setInt(1, profileId);
                ps.setString(2, r.name());
                ps.setString(3, r.name().toLowerCase(Locale.ROOT));
                ps.setString(4, r.address());
                ps.setInt(5, r.port());
                ps.setString(6, r.code());
                ps.setString(7, r.color());
                ps.setTimestamp(8, new Timestamp(r.lastSeen()));
                ps.executeUpdate();
                del.setInt(1, profileId);
                del.setInt(2, profileId);
                del.setInt(3, keep);
                del.executeUpdate();
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            }
        } catch (SQLException e) {
            throw DataAccessException.of("save the friend", e);
        }
    }

    public void delete(int profileId, String friendName) {
        try (Connection c = db.connect();
             PreparedStatement ps = c.prepareStatement("DELETE FROM contacts WHERE profile_id = ? AND friend_key = ?")) {
            ps.setInt(1, profileId);
            ps.setString(2, friendName.toLowerCase(Locale.ROOT));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw DataAccessException.of("remove the friend", e);
        }
    }
}
