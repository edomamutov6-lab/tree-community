package kg.ec.treecommunity.db;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import org.junit.jupiter.api.Assumptions;

/**
 * The test database. Tests that need PostgreSQL call {@link #fresh()}: it connects to
 * {@code tree_community_test} (user/password postgres), creates the tables and empties them.
 * If PostgreSQL is not available the tests are skipped (not failed), so "mvn verify" still works.
 *
 * <p>Other settings: {@code mvn verify -Dtest.db.url=... -Dtest.db.user=... -Dtest.db.password=...}
 */
public final class TestDb {

    private TestDb() {
    }

    public static DbConfig config() {
        return new DbConfig(
                System.getProperty("test.db.url", "jdbc:postgresql://localhost:5432/tree_community_test"),
                System.getProperty("test.db.user", "postgres"),
                System.getProperty("test.db.password", "postgres"));
    }

    /** A ready, empty test database (or the test is skipped when PostgreSQL is not there). */
    public static Database fresh() {
        Database db = new Database(config());
        try {
            db.start();
        } catch (DataAccessException e) {
            Assumptions.abort("PostgreSQL test database is not available: " + e.getMessage());
        }
        try (Connection c = db.connect(); Statement st = c.createStatement()) {
            st.execute("TRUNCATE profiles, contacts, gardens, chat_messages, game_results RESTART IDENTITY CASCADE");
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        return db;
    }

    /** Runs one SQL query that returns a single number (for checks in tests). */
    public static long count(Database db, String sql) {
        try (Connection c = db.connect(); Statement st = c.createStatement(); var rs = st.executeQuery(sql)) {
            rs.next();
            return rs.getLong(1);
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
    }
}
