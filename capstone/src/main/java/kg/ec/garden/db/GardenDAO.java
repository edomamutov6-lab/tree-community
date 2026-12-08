package kg.ec.garden.db;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.Date;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;
import kg.ec.garden.model.Member;
import kg.ec.garden.model.Tree;
import kg.ec.garden.model.Watering;

/**
 * The only class that talks to PostgreSQL. It holds the connection settings and every JDBC query.
 * All queries are parameterized (PreparedStatement with ?), so user input is never put into SQL text.
 * Each method opens a connection and closes it with try-with-resources.
 */
public class GardenDAO {

    /** Used when db.properties is missing or has no such line. */
    public static final String DEFAULT_URL = "jdbc:postgresql://localhost:5432/garden_registry";
    public static final String DEFAULT_USER = "postgres";
    public static final String DEFAULT_PASSWORD = "postgres";
    /** Seconds to wait for PostgreSQL before saying it is not reachable. */
    private static final int LOGIN_TIMEOUT_SECONDS = 5;

    private final String url;
    private final String user;
    private final String password;

    public GardenDAO(String url, String user, String password) {
        this.url = url;
        this.user = user;
        this.password = password;
    }

    /**
     * Reads the settings from db.properties in the folder the app was started from.
     * Without that file: localhost:5432, database garden_registry, user and password "postgres".
     */
    public static GardenDAO fromProperties() {
        Properties p = new Properties();
        Path file = Path.of("db.properties");
        if (Files.isRegularFile(file)) {
            try (Reader r = Files.newBufferedReader(file)) {
                p.load(r);
            } catch (IOException e) {
                throw new DataException("Could not read db.properties: " + e.getMessage(), e);
            }
        }
        return new GardenDAO(
                p.getProperty("db.url", DEFAULT_URL).strip(),
                p.getProperty("db.user", DEFAULT_USER).strip(),
                p.getProperty("db.password", DEFAULT_PASSWORD));
    }

    public String getUrl() {
        return url;
    }

    private Connection connect() throws SQLException {
        DriverManager.setLoginTimeout(LOGIN_TIMEOUT_SECONDS); // don't wait long if PostgreSQL is not running
        return DriverManager.getConnection(url, user, password);
    }

    // ------------------------------------------------------------------ set-up

    /** Creates the three tables if they don't exist yet (runs schema.sql). */
    public void createTables() {
        String script;
        try (InputStream in = GardenDAO.class.getResourceAsStream("/kg/ec/garden/schema.sql")) {
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException | NullPointerException e) {
            throw new DataException("schema.sql is missing from the app.", e);
        }
        StringBuilder sql = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.strip().startsWith("--")) sql.append(line).append('\n'); // drop comment lines
        }
        try (Connection c = connect(); Statement st = c.createStatement()) {
            for (String statement : sql.toString().split(";")) {
                if (!statement.isBlank()) st.execute(statement);
            }
        } catch (SQLException e) {
            throw error("create the tables", e);
        }
    }

    // ------------------------------------------------------------------ members

    /** Inserts a member and returns the new id. */
    public int addMember(String name, String email) {
        String sql = "INSERT INTO members (name, email) VALUES (?, ?) RETURNING id";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, email);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw error("add the member", e);
        }
    }

    /** All members, A to Z. */
    public List<Member> getAllMembers() {
        String sql = "SELECT id, name, email, joined_on FROM members ORDER BY lower(name), id";
        List<Member> list = new ArrayList<>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                list.add(new Member(rs.getInt("id"), rs.getString("name"), rs.getString("email"),
                        rs.getDate("joined_on").toLocalDate()));
            }
        } catch (SQLException e) {
            throw error("load the members", e);
        }
        return list;
    }

    /** Deletes a member. Returns false when there is no member with this id. */
    public boolean deleteMember(int id) {
        return deleteById("DELETE FROM members WHERE id = ?", id, "delete the member");
    }

    // ------------------------------------------------------------------ trees

    public int addTree(String species, String location, LocalDate plantedOn, int memberId) {
        String sql = "INSERT INTO trees (species, location, planted_on, member_id) VALUES (?, ?, ?, ?) RETURNING id";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, species);
            ps.setString(2, location);
            ps.setDate(3, Date.valueOf(plantedOn));
            ps.setInt(4, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw error("add the tree", e);
        }
    }

    /** All trees, newest first. */
    public List<Tree> getAllTrees() {
        return searchTrees("", 0);
    }

    /**
     * Trees whose species or location contains {@code text} (any case).
     * memberId 0 = planted by anyone, otherwise only trees planted by that member.
     */
    public List<Tree> searchTrees(String text, int memberId) {
        String sql = "SELECT t.id, t.species, t.location, t.planted_on, t.member_id, m.name "
                + "FROM trees t JOIN members m ON m.id = t.member_id "
                + "WHERE (lower(t.species) LIKE ? OR lower(t.location) LIKE ?) AND (? = 0 OR t.member_id = ?) "
                + "ORDER BY t.planted_on DESC, t.id DESC";
        String pattern = "%" + text.toLowerCase().replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
        List<Tree> list = new ArrayList<>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, pattern);
            ps.setString(2, pattern);
            ps.setInt(3, memberId);
            ps.setInt(4, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Tree(rs.getInt(1), rs.getString(2), rs.getString(3),
                            rs.getDate(4).toLocalDate(), rs.getInt(5), rs.getString(6)));
                }
            }
        } catch (SQLException e) {
            throw error("search the trees", e);
        }
        return list;
    }

    /** Deletes a tree (its waterings go too). Returns false when there is no tree with this id. */
    public boolean deleteTree(int id) {
        return deleteById("DELETE FROM trees WHERE id = ?", id, "delete the tree");
    }

    // ------------------------------------------------------------------ waterings

    public int addWatering(int treeId, int memberId, LocalDate wateredOn, BigDecimal liters) {
        String sql = "INSERT INTO waterings (tree_id, member_id, watered_on, liters) VALUES (?, ?, ?, ?) RETURNING id";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, treeId);
            ps.setInt(2, memberId);
            ps.setDate(3, Date.valueOf(wateredOn));
            ps.setBigDecimal(4, liters);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw error("save the watering", e);
        }
    }

    /** Waterings of one tree, or of all trees when treeId is 0. Newest first. */
    public List<Watering> getWaterings(int treeId) {
        String sql = "SELECT w.id, w.tree_id, t.species, w.member_id, m.name, w.watered_on, w.liters "
                + "FROM waterings w JOIN trees t ON t.id = w.tree_id JOIN members m ON m.id = w.member_id "
                + "WHERE ? = 0 OR w.tree_id = ? ORDER BY w.watered_on DESC, w.id DESC";
        List<Watering> list = new ArrayList<>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, treeId);
            ps.setInt(2, treeId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Watering(rs.getInt(1), rs.getInt(2), "#" + rs.getInt(2) + " " + rs.getString(3),
                            rs.getInt(4), rs.getString(5), rs.getDate(6).toLocalDate(), rs.getBigDecimal(7)));
                }
            }
        } catch (SQLException e) {
            throw error("load the waterings", e);
        }
        return list;
    }

    /** Total liters a tree got (0 when it was never watered). */
    public BigDecimal totalLiters(int treeId) {
        String sql = "SELECT COALESCE(SUM(liters), 0) FROM waterings WHERE tree_id = ?";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, treeId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getBigDecimal(1);
            }
        } catch (SQLException e) {
            throw error("count the liters", e);
        }
    }

    // ------------------------------------------------------------------ editing

    /** Changes a member's name and email. Returns false when there is no member with this id. */
    public boolean updateMember(int id, String name, String email) {
        String sql = "UPDATE members SET name = ?, email = ? WHERE id = ?";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, name);
            ps.setString(2, email);
            ps.setInt(3, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw error("update the member", e);
        }
    }

    /** Changes a tree. Returns false when there is no tree with this id. */
    public boolean updateTree(int id, String species, String location, LocalDate plantedOn, int memberId) {
        String sql = "UPDATE trees SET species = ?, location = ?, planted_on = ?, member_id = ? WHERE id = ?";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, species);
            ps.setString(2, location);
            ps.setDate(3, Date.valueOf(plantedOn));
            ps.setInt(4, memberId);
            ps.setInt(5, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw error("update the tree", e);
        }
    }

    /** Earliest watering of a tree, or null when it was never watered (a new planting date can't be after it). */
    public LocalDate firstWatering(int treeId) {
        String sql = "SELECT MIN(watered_on) FROM waterings WHERE tree_id = ?";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, treeId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                Date d = rs.getDate(1);
                return d == null ? null : d.toLocalDate();
            }
        } catch (SQLException e) {
            throw error("check the waterings", e);
        }
    }

    // ------------------------------------------------------------------ dashboard

    /** One number per label, for the charts, e.g. ("Apple", 3). Kept in the order of the query. */
    public record Count(String label, double value) {}

    /** How many members, trees and waterings there are, and all liters together. */
    public double[] totals() {
        String sql = "SELECT (SELECT COUNT(*) FROM members), (SELECT COUNT(*) FROM trees), "
                + "(SELECT COUNT(*) FROM waterings), (SELECT COALESCE(SUM(liters), 0) FROM waterings)";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            rs.next();
            return new double[] {rs.getLong(1), rs.getLong(2), rs.getLong(3), rs.getDouble(4)};
        } catch (SQLException e) {
            throw error("count the totals", e);
        }
    }

    /** Number of trees of each species, most common first. */
    public List<Count> treesBySpecies() {
        return counts("SELECT species, COUNT(*) FROM trees GROUP BY species ORDER BY COUNT(*) DESC, species",
                "count the species");
    }

    /** Liters each member has given, most first (members who never watered are left out). */
    public List<Count> litersByMember() {
        return counts("SELECT m.name, SUM(w.liters) FROM waterings w JOIN members m ON m.id = w.member_id "
                + "GROUP BY m.id, m.name ORDER BY SUM(w.liters) DESC, m.name", "count the liters per member");
    }

    /** Trees that were never watered or not for {@code days} days: they need water. */
    public List<Tree> thirstyTrees(int days) {
        String sql = "SELECT t.id, t.species, t.location, t.planted_on, t.member_id, m.name "
                + "FROM trees t JOIN members m ON m.id = t.member_id "
                + "LEFT JOIN waterings w ON w.tree_id = t.id "
                + "GROUP BY t.id, m.name HAVING COALESCE(MAX(w.watered_on), t.planted_on) < ? "
                + "ORDER BY COALESCE(MAX(w.watered_on), t.planted_on), t.id";
        List<Tree> list = new ArrayList<>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(LocalDate.now().minusDays(days)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Tree(rs.getInt(1), rs.getString(2), rs.getString(3),
                            rs.getDate(4).toLocalDate(), rs.getInt(5), rs.getString(6)));
                }
            }
        } catch (SQLException e) {
            throw error("find thirsty trees", e);
        }
        return list;
    }

    private List<Count> counts(String sql, String action) {
        List<Count> list = new ArrayList<>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) list.add(new Count(rs.getString(1), rs.getDouble(2)));
        } catch (SQLException e) {
            throw error(action, e);
        }
        return list;
    }

    // ------------------------------------------------------------------ reports (a period of dates)

    /** Waterings, liters, members who watered and trees that got water between two dates (both included). */
    public double[] periodTotals(LocalDate from, LocalDate to) {
        String sql = "SELECT COUNT(*), COALESCE(SUM(liters), 0), COUNT(DISTINCT member_id), COUNT(DISTINCT tree_id) "
                + "FROM waterings WHERE watered_on BETWEEN ? AND ?";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return new double[] {rs.getLong(1), rs.getDouble(2), rs.getLong(3), rs.getLong(4)};
            }
        } catch (SQLException e) {
            throw error("count the period", e);
        }
    }

    /** Liters per week (label = Monday of the week, yyyy-mm-dd), oldest week first. */
    public List<Count> litersByWeek(LocalDate from, LocalDate to) {
        return periodCounts("SELECT to_char(date_trunc('week', watered_on), 'YYYY-MM-DD') AS week, SUM(liters) "
                + "FROM waterings WHERE watered_on BETWEEN ? AND ? GROUP BY week ORDER BY week", from, to);
    }

    /** Liters per member in the period, most first. */
    public List<Count> litersByMember(LocalDate from, LocalDate to) {
        return periodCounts("SELECT m.name, SUM(w.liters) FROM waterings w JOIN members m ON m.id = w.member_id "
                + "WHERE w.watered_on BETWEEN ? AND ? GROUP BY m.id, m.name ORDER BY SUM(w.liters) DESC, m.name", from, to);
    }

    /** Liters per tree in the period (label "#3 Apple - Park"), most first. */
    public List<Count> litersByTree(LocalDate from, LocalDate to) {
        return periodCounts("SELECT '#' || t.id || ' ' || t.species || ' - ' || t.location, SUM(w.liters) "
                + "FROM waterings w JOIN trees t ON t.id = w.tree_id "
                + "WHERE w.watered_on BETWEEN ? AND ? GROUP BY t.id ORDER BY SUM(w.liters) DESC, t.id", from, to);
    }

    private List<Count> periodCounts(String sql, LocalDate from, LocalDate to) {
        List<Count> list = new ArrayList<>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setDate(1, Date.valueOf(from));
            ps.setDate(2, Date.valueOf(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(new Count(rs.getString(1), rs.getDouble(2)));
            }
        } catch (SQLException e) {
            throw error("build the report", e);
        }
        return list;
    }

    /** True when some member already uses this email (checked before importing). */
    public boolean emailExists(String email) {
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement("SELECT 1 FROM members WHERE email = ?")) {
            ps.setString(1, email);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        } catch (SQLException e) {
            throw error("check the email", e);
        }
    }

    // ------------------------------------------------------------------ helpers

    private boolean deleteById(String sql, int id, String action) {
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw error(action, e);
        }
    }

    /**
     * Turns an SQLException into a sentence for the user. SQLState codes:
     * https://www.postgresql.org/docs/current/errcodes-appendix.html
     */
    static DataException error(String action, SQLException e) {
        String state = e.getSQLState() == null ? "" : e.getSQLState();
        String reason;
        if (state.startsWith("08")) {
            reason = "PostgreSQL is not reachable. Is it running? Check db.url in db.properties.";
        } else {
            reason = switch (state) {
                case "28P01", "28000" -> "PostgreSQL rejected the user name or password. Check db.properties.";
                case "3D000" -> "The database does not exist. Create it: CREATE DATABASE garden_registry;";
                case "23505" -> "This email is already used by another member.";
                case "23503" -> action.startsWith("delete")
                        ? "It is still used by other records (for example a member who planted trees). Delete those first."
                        : "The selected member or tree no longer exists. Refresh the list and try again.";
                case "23514", "22001", "22003" -> "A value is too long or out of range.";
                default -> e.getMessage();
            };
        }
        return new DataException("Could not " + action + ": " + reason, e);
    }
}
