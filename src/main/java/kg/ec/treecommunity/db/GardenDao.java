package kg.ec.treecommunity.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Optional;

/** Data access for the {@code gardens} table: the tree and flowers that a profile hosts. */
public class GardenDao {

    /** Everything needed to restore a garden. lastUpdateMillis = when health was last recalculated. */
    public record Row(double health, double hostFlower, double guestFlower, int streak, long lastWaterDay,
                      long lastUpdateMillis) {}

    private final Database db;

    public GardenDao(Database db) {
        this.db = db;
    }

    public Optional<Row> find(int profileId) {
        String sql = "SELECT health, host_flower, guest_flower, streak, last_water_day, last_update "
                + "FROM gardens WHERE profile_id = ?";
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, profileId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new Row(rs.getDouble(1), rs.getDouble(2), rs.getDouble(3), rs.getInt(4),
                        rs.getLong(5), rs.getTimestamp(6).getTime()));
            }
        } catch (SQLException e) {
            throw DataAccessException.of("load the garden", e);
        }
    }

    /** Inserts the garden, or updates it when the profile already has one. */
    public void save(int profileId, Row g) {
        String sql = "INSERT INTO gardens (profile_id, health, host_flower, guest_flower, streak, last_water_day, last_update) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?) "
                + "ON CONFLICT (profile_id) DO UPDATE SET health = EXCLUDED.health, host_flower = EXCLUDED.host_flower, "
                + "guest_flower = EXCLUDED.guest_flower, streak = EXCLUDED.streak, "
                + "last_water_day = EXCLUDED.last_water_day, last_update = EXCLUDED.last_update";
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, profileId);
            ps.setDouble(2, g.health());
            ps.setDouble(3, g.hostFlower());
            ps.setDouble(4, g.guestFlower());
            ps.setInt(5, g.streak());
            ps.setLong(6, g.lastWaterDay());
            ps.setTimestamp(7, new Timestamp(g.lastUpdateMillis()));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw DataAccessException.of("save the garden", e);
        }
    }
}
