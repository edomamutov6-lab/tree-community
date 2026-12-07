package kg.ec.treecommunity.db;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

/**
 * The connection to PostgreSQL (plain JDBC, no frameworks).
 *
 * <p>Every DAO asks for a new connection with {@link #connect()} and closes it with try-with-resources.
 * For one local user this is simple and fast enough, and a lost connection never breaks the app for good.
 */
public final class Database {

    /** The schema script inside the jar (src/main/resources/db/schema.sql). */
    public static final String SCHEMA_RESOURCE = "/db/schema.sql";

    private final DbConfig config;

    public Database(DbConfig config) {
        this.config = config;
    }

    public DbConfig config() {
        return config;
    }

    /** Opens a new connection. The caller must close it (use try-with-resources). */
    public Connection connect() throws SQLException {
        DriverManager.setLoginTimeout(5); // don't hang for long if PostgreSQL is not running
        return DriverManager.getConnection(config.url(), config.user(), config.password());
    }

    /**
     * Checks the connection and creates the tables if they are missing.
     * Called once when the app starts.
     *
     * @throws DataAccessException with an explanation the user can act on
     */
    public void start() {
        try (Connection c = connect()) {
            runScript(c, readSchema());
        } catch (SQLException e) {
            throw new DataAccessException(explain(e), e);
        }
    }

    /** Runs every statement of the script in one transaction: all of it or nothing. */
    static void runScript(Connection c, String script) throws SQLException {
        boolean auto = c.getAutoCommit();
        c.setAutoCommit(false);
        try (Statement st = c.createStatement()) {
            for (String sql : splitStatements(script)) st.execute(sql);
            c.commit();
        } catch (SQLException e) {
            c.rollback();
            throw e;
        } finally {
            c.setAutoCommit(auto);
        }
    }

    /** Splits a script into statements: drops "--" comments, splits on ";". (Enough for our schema.sql.) */
    static List<String> splitStatements(String script) {
        StringBuilder clean = new StringBuilder();
        for (String line : script.split("\\R")) {
            int comment = line.indexOf("--");
            clean.append(comment >= 0 ? line.substring(0, comment) : line).append('\n');
        }
        List<String> statements = new ArrayList<>();
        for (String part : clean.toString().split(";")) {
            if (!part.isBlank()) statements.add(part.strip());
        }
        return statements;
    }

    static String readSchema() {
        try (InputStream in = Database.class.getResourceAsStream(SCHEMA_RESOURCE)) {
            if (in == null) throw new IllegalStateException("schema.sql is missing from the app");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("Could not read schema.sql", e);
        }
    }

    /**
     * Turns an SQLException into a sentence that says what to do.
     * SQLState codes: https://www.postgresql.org/docs/current/errcodes-appendix.html
     */
    public static String explain(SQLException e) {
        String state = e.getSQLState() == null ? "" : e.getSQLState();
        if (state.startsWith("08")) {
            return "PostgreSQL is not reachable. Is it installed and running? Check host and port.";
        }
        return switch (state) {
            case "28P01", "28000" -> "PostgreSQL rejected the user name or password.";
            case "3D000" -> "The database does not exist yet. Create it in pgAdmin or psql: CREATE DATABASE tree_community;";
            case "23505" -> "This value already exists.";
            case "23514", "22001" -> "The value is not allowed (too long or out of range).";
            default -> e.getMessage() == null ? "Database error." : e.getMessage();
        };
    }
}
