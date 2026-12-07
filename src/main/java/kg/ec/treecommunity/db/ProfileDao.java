package kg.ec.treecommunity.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Data access for the {@code profiles} table. Only SQL lives here; the rules
 * (name length, password hashing, colors) are in {@code model.Profiles}.
 * All queries use PreparedStatement, so user input is never glued into SQL.
 */
public class ProfileDao {

    /** A profile row as it is stored, including the password salt and hash (Base64). */
    public record Row(int id, String name, String salt, String hash, String color, String roomCode) {}

    private final Database db;

    public ProfileDao(Database db) {
        this.db = db;
    }

    /** Finds a profile by its lower-case name key. */
    public Optional<Row> findByKey(String nameKey) {
        String sql = "SELECT id, name, password_salt, password_hash, flower_color, room_code FROM profiles WHERE name_key = ?";
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, nameKey);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return Optional.empty();
                return Optional.of(new Row(rs.getInt(1), rs.getString(2), rs.getString(3),
                        rs.getString(4), rs.getString(5), rs.getString(6)));
            }
        } catch (SQLException e) {
            throw DataAccessException.of("read the profile", e);
        }
    }

    /** Inserts a new profile and returns its id. */
    public int insert(String name, String nameKey, String salt, String hash, String color, String roomCode) {
        String sql = "INSERT INTO profiles (name, name_key, password_salt, password_hash, flower_color, room_code) "
                + "VALUES (?, ?, ?, ?, ?, ?) RETURNING id";
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, nameKey);
            ps.setString(3, salt);
            ps.setString(4, hash);
            ps.setString(5, color);
            ps.setString(6, roomCode);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw DataAccessException.of("save the profile", e);
        }
    }

    public void updateColor(int id, String color) {
        try (Connection c = db.connect();
             PreparedStatement ps = c.prepareStatement("UPDATE profiles SET flower_color = ? WHERE id = ?")) {
            ps.setString(1, color);
            ps.setInt(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw DataAccessException.of("change the color", e);
        }
    }

    /** All profile names, A to Z (shown on the sign-in screen). */
    public List<String> names() {
        List<String> names = new ArrayList<>();
        try (Connection c = db.connect();
             PreparedStatement ps = c.prepareStatement("SELECT name FROM profiles ORDER BY name_key");
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) names.add(rs.getString(1));
        } catch (SQLException e) {
            throw DataAccessException.of("read the profiles", e);
        }
        return names;
    }

    /** Deletes a profile with everything that belongs to it (ON DELETE CASCADE). */
    public void delete(int id) {
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement("DELETE FROM profiles WHERE id = ?")) {
            ps.setInt(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw DataAccessException.of("delete the profile", e);
        }
    }
}
