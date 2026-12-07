package kg.ec.treecommunity.db;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/** Data access for the {@code game_results} table. */
public class GameResultDao {

    /** Wins, losses and draws of one game (one row of the stats table). */
    public record Score(String game, int wins, int losses, int draws) {
        public int played() {
            return wins + losses + draws;
        }
    }

    private final Database db;

    public GameResultDao(Database db) {
        this.db = db;
    }

    /** result: 'W' win, 'L' loss, 'D' draw. */
    public void add(int profileId, String game, String opponent, char result) {
        String sql = "INSERT INTO game_results (profile_id, game, opponent, result) VALUES (?, ?, ?, ?)";
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, profileId);
            ps.setString(2, game);
            ps.setString(3, opponent);
            ps.setString(4, String.valueOf(result));
            ps.executeUpdate();
        } catch (SQLException e) {
            throw DataAccessException.of("save the game result", e);
        }
    }

    /** Wins / losses / draws per game for one profile, counted by PostgreSQL (GROUP BY). */
    public List<Score> scores(int profileId) {
        String sql = "SELECT game, "
                + "COUNT(*) FILTER (WHERE result = 'W'), "
                + "COUNT(*) FILTER (WHERE result = 'L'), "
                + "COUNT(*) FILTER (WHERE result = 'D') "
                + "FROM game_results WHERE profile_id = ? GROUP BY game ORDER BY game";
        List<Score> list = new ArrayList<>();
        try (Connection c = db.connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, profileId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(new Score(rs.getString(1), rs.getInt(2), rs.getInt(3), rs.getInt(4)));
            }
        } catch (SQLException e) {
            throw DataAccessException.of("load the game stats", e);
        }
        return list;
    }
}
