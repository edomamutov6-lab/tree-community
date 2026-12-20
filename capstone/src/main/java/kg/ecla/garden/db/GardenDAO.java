package kg.ecla.garden.db;

import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import kg.ecla.garden.model.Member;
import kg.ecla.garden.model.Tree;
import kg.ecla.garden.model.UserAccount;
import kg.ecla.garden.model.Watering;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

/**
 * The only class that talks to the database: a SQLite file (by default {@code garden.db} in the
 * folder {@code .garden-registry} in the user's home folder). It holds every JDBC query.
 * All queries are parameterized (PreparedStatement with ?), so user input is never put into SQL text.
 * Each method opens a connection and closes it with try-with-resources.
 */
public class GardenDAO {

    /** Folder in the user's home folder where the database file is kept. */
    public static final String FOLDER = ".garden-registry";
    /** Name of the database file in that folder. */
    public static final String FILE_NAME = "garden.db";
    /** Seconds to wait when another connection is writing, before saying the database is busy. */
    private static final int BUSY_TIMEOUT_MILLIS = 5000;

    private final Path file;

    /** Uses this database file. It is created on the first connection if the folder exists. */
    public GardenDAO(Path file) {
        this.file = file;
    }

    /**
     * The database file in the user's home folder: ~/.garden-registry/garden.db
     * (on Windows C:\Users\NAME\.garden-registry\garden.db). The folder is created when it is missing.
     * Another file can be chosen with -Dgarden.db=PATH, for example for a demo.
     */
    public static GardenDAO inHomeFolder() {
        String chosen = System.getProperty("garden.db");
        Path file = chosen != null && !chosen.isBlank()
                ? Path.of(chosen.strip())
                : Path.of(System.getProperty("user.home"), FOLDER, FILE_NAME);
        Path folder = file.toAbsolutePath().getParent();
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            throw new DataException("Could not create the folder " + folder + ": " + e.getMessage(), e);
        }
        return new GardenDAO(file);
    }

    /** Where the database file is, for the status line of the window. */
    public Path getFile() {
        return file;
    }

    private Connection connect() throws SQLException {
        Properties p = new Properties();
        p.setProperty("foreign_keys", "true"); // SQLite checks REFERENCES only when this is on
        p.setProperty("busy_timeout", String.valueOf(BUSY_TIMEOUT_MILLIS));
        return DriverManager.getConnection("jdbc:sqlite:" + file.toAbsolutePath(), p);
    }

    // ------------------------------------------------------------------ set-up

    /** Version of schema.sql, kept in the file with PRAGMA user_version. */
    public static final int SCHEMA_VERSION = 3;

    /**
     * Creates the tables if they don't exist yet (runs schema.sql) and marks the file with SCHEMA_VERSION.
     * A file made by an early test version (before encryption) is refused with an explanation.
     */
    public void createTables() {
        String script;
        try (InputStream in = GardenDAO.class.getResourceAsStream("/kg/ecla/garden/schema.sql")) {
            script = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException | NullPointerException e) {
            throw new DataException("schema.sql is missing from the app.", e);
        }
        StringBuilder sql = new StringBuilder();
        for (String line : script.split("\\R")) {
            if (!line.strip().startsWith("--")) sql.append(line).append('\n'); // drop comment lines
        }
        try (Connection c = connect(); Statement st = c.createStatement()) {
            int version;
            try (ResultSet rs = st.executeQuery("PRAGMA user_version")) {
                version = rs.next() ? rs.getInt(1) : 0;
            }
            boolean hasTables;
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' AND name = 'members'")) {
                hasTables = rs.next() && rs.getInt(1) > 0;
            }
            if (hasTables && version < SCHEMA_VERSION) {
                throw new DataException("This database file was made by an early test version of Garden Registry. "
                        + "Rename or delete " + file.toAbsolutePath() + " and start the app again.", null);
            }
            for (String statement : sql.toString().split(";")) {
                if (!statement.isBlank()) st.execute(statement);
            }
            st.execute("PRAGMA user_version = " + SCHEMA_VERSION); // a constant, not user input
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
                        date(rs.getString("joined_on"))));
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
            ps.setString(3, text(plantedOn));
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
        return getTrees(0);
    }

    /**
     * Trees planted by one member (memberId 0 = by anyone), newest first.
     * The text search is done in Java by GardenService, because the location is encrypted.
     */
    public List<Tree> getTrees(int memberId) {
        String sql = "SELECT t.id, t.species, t.location, t.planted_on, t.member_id, m.name "
                + "FROM trees t JOIN members m ON m.id = t.member_id "
                + "WHERE ? = 0 OR t.member_id = ? "
                + "ORDER BY t.planted_on DESC, t.id DESC";
        List<Tree> list = new ArrayList<>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, memberId);
            ps.setInt(2, memberId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Tree(rs.getInt(1), rs.getString(2), rs.getString(3),
                            date(rs.getString(4)), rs.getInt(5), rs.getString(6)));
                }
            }
        } catch (SQLException e) {
            throw error("load the trees", e);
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
            ps.setString(3, text(wateredOn));
            ps.setBigDecimal(4, liters);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw error("save the watering", e);
        }
    }

    /** Changes a watering. Returns false when there is no watering with this id. */
    public boolean updateWatering(int id, int treeId, int memberId, LocalDate wateredOn, BigDecimal liters) {
        String sql = "UPDATE waterings SET tree_id = ?, member_id = ?, watered_on = ?, liters = ? WHERE id = ?";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, treeId);
            ps.setInt(2, memberId);
            ps.setString(3, text(wateredOn));
            ps.setBigDecimal(4, liters);
            ps.setInt(5, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw error("update the watering", e);
        }
    }

    /** Deletes a watering. Returns false when there is no watering with this id. */
    public boolean deleteWatering(int id) {
        return deleteById("DELETE FROM waterings WHERE id = ?", id, "delete the watering");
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
                            rs.getInt(4), rs.getString(5), date(rs.getString(6)), rs.getBigDecimal(7)));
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
            ps.setString(3, text(plantedOn));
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
                String first = rs.getString(1);
                return first == null ? null : date(first);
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
            ps.setString(1, text(LocalDate.now().minusDays(days)));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    list.add(new Tree(rs.getInt(1), rs.getString(2), rs.getString(3),
                            date(rs.getString(4)), rs.getInt(5), rs.getString(6)));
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
            ps.setString(1, text(from));
            ps.setString(2, text(to));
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
        return periodCounts("SELECT date(watered_on, 'weekday 0', '-6 days') AS week, SUM(liters) "
                + "FROM waterings WHERE watered_on BETWEEN ? AND ? GROUP BY week ORDER BY week", from, to);
    }

    /** Liters per member in the period, most first. */
    public List<Count> litersByMember(LocalDate from, LocalDate to) {
        return periodCounts("SELECT m.name, SUM(w.liters) FROM waterings w JOIN members m ON m.id = w.member_id "
                + "WHERE w.watered_on BETWEEN ? AND ? GROUP BY m.id, m.name ORDER BY SUM(w.liters) DESC, m.name", from, to);
    }

    /** Liters one tree got in a period; location is still encrypted here. */
    public record TreeLiters(int treeId, String species, String location, double liters) {}

    /** Liters per tree in the period, most first. */
    public List<TreeLiters> litersByTree(LocalDate from, LocalDate to) {
        String sql = "SELECT t.id, t.species, t.location, SUM(w.liters) FROM waterings w JOIN trees t ON t.id = w.tree_id "
                + "WHERE w.watered_on BETWEEN ? AND ? GROUP BY t.id ORDER BY SUM(w.liters) DESC, t.id";
        List<TreeLiters> list = new ArrayList<>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, text(from));
            ps.setString(2, text(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(new TreeLiters(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getDouble(4)));
            }
        } catch (SQLException e) {
            throw error("build the report", e);
        }
        return list;
    }

    private List<Count> periodCounts(String sql, LocalDate from, LocalDate to) {
        List<Count> list = new ArrayList<>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, text(from));
            ps.setString(2, text(to));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) list.add(new Count(rs.getString(1), rs.getDouble(2)));
            }
        } catch (SQLException e) {
            throw error("build the report", e);
        }
        return list;
    }

    // ------------------------------------------------------------------ encrypted columns

    /** id -> email as stored (encrypted, or plain in rows added by sample-data.sql). */
    public Map<Integer, String> storedEmails() {
        return idValues("SELECT id, email FROM members ORDER BY id", "load the emails");
    }

    /** id -> location as stored. */
    public Map<Integer, String> storedLocations() {
        return idValues("SELECT id, location FROM trees ORDER BY id", "load the locations");
    }

    public void setStoredEmail(int memberId, String stored) {
        setValue("UPDATE members SET email = ? WHERE id = ?", memberId, stored, "save the email");
    }

    public void setStoredLocation(int treeId, String stored) {
        setValue("UPDATE trees SET location = ? WHERE id = ?", treeId, stored, "save the location");
    }

    private Map<Integer, String> idValues(String sql, String action) {
        Map<Integer, String> map = new LinkedHashMap<>();
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) map.put(rs.getInt(1), rs.getString(2));
        } catch (SQLException e) {
            throw error(action, e);
        }
        return map;
    }

    private void setValue(String sql, int id, String value, String action) {
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, value);
            ps.setInt(2, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw error(action, e);
        }
    }

    // ------------------------------------------------------------------ account (login)

    /** How many accounts exist: 0 on the very first start. */
    public int countUsers() {
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM users");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        } catch (SQLException e) {
            throw error("check the account", e);
        }
    }

    /** Saves the account with the hash and salt of its password (never the password itself). */
    public int addUser(String username, String passwordHash, String salt, String keySalt, int iterations) {
        String sql = "INSERT INTO users (username, password_hash, salt, key_salt, iterations) VALUES (?, ?, ?, ?, ?) RETURNING id";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, passwordHash);
            ps.setString(3, salt);
            ps.setString(4, keySalt);
            ps.setInt(5, iterations);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        } catch (SQLException e) {
            throw error("create the account", e);
        }
    }

    /** The account of the app (the first one), or null before it is created. */
    public UserAccount findAccount() {
        String sql = "SELECT id, username, password_hash, salt, key_salt, iterations, failed_logins, locked_until "
                + "FROM users ORDER BY id LIMIT 1";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            if (!rs.next()) return null;
            String locked = rs.getString(8);
            return new UserAccount(rs.getInt(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5),
                    rs.getInt(6), rs.getInt(7), locked == null ? null : LocalDateTime.parse(locked));
        } catch (SQLException e) {
            throw error("load the account", e);
        }
    }

    /** Remembers wrong passwords in a row and, after too many, until when the account is locked (null = not locked). */
    public void saveLoginState(int userId, int failedLogins, LocalDateTime lockedUntil) {
        String sql = "UPDATE users SET failed_logins = ?, locked_until = ? WHERE id = ?";
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, failedLogins);
            ps.setString(2, lockedUntil == null ? null : lockedUntil.toString());
            ps.setInt(3, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw error("save the login state", e);
        }
    }

    // ------------------------------------------------------------------ backup and restore

    /** First 16 bytes of every SQLite database file. */
    private static final byte[] SQLITE_HEADER = "SQLite format 3\0".getBytes(StandardCharsets.US_ASCII);

    /**
     * Writes a full copy of the database to target with SQLite's VACUUM INTO (a consistent copy, even while the app runs).
     * The emails and locations stay encrypted in the copy; the account and its password hash are in it too.
     * An existing target file is replaced (the file chooser has already asked).
     */
    public void backupTo(Path target) {
        try {
            Files.deleteIfExists(target); // VACUUM INTO refuses to overwrite
        } catch (IOException e) {
            throw new DataException("Could not replace " + target + ": " + e.getMessage(), e);
        }
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement("VACUUM INTO ?")) {
            ps.setString(1, target.toAbsolutePath().toString());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw error("write the backup", e);
        }
    }

    /**
     * Replaces the database with a backup. The backup is copied to a temporary file and checked there first
     * (SQLite file, not damaged, made by this version, has the account), so a wrong file changes nothing.
     * The current database is kept next to it as garden.db.before-restore, in case the wrong backup was chosen.
     */
    public void restoreFrom(Path backup) {
        Path folder = file.toAbsolutePath().getParent();
        Path temp = folder.resolve(file.getFileName() + ".restoring");
        try {
            Files.copy(backup, temp, StandardCopyOption.REPLACE_EXISTING);
            checkBackup(temp);
            if (Files.exists(file)) backupTo(folder.resolve(file.getFileName() + ".before-restore"));
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            throw new DataException("Could not restore " + backup.getFileName() + ": " + e.getMessage(), e);
        } finally {
            try {
                Files.deleteIfExists(temp);
            } catch (IOException ignored) {
                // only a leftover temporary file
            }
        }
    }

    /** Throws a DataException with the reason when the file is not a usable Garden Registry backup. */
    static void checkBackup(Path candidate) throws IOException {
        byte[] head;
        try (InputStream in = Files.newInputStream(candidate)) {
            head = in.readNBytes(SQLITE_HEADER.length);
        }
        if (!Arrays.equals(head, SQLITE_HEADER)) {
            throw new DataException("This file is not a Garden Registry backup (it is not a SQLite database).", null);
        }
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + candidate.toAbsolutePath());
             Statement st = c.createStatement()) {
            try (ResultSet rs = st.executeQuery("PRAGMA integrity_check")) {
                if (!rs.next() || !"ok".equals(rs.getString(1))) {
                    throw new DataException("The backup file is damaged (SQLite integrity check failed).", null);
                }
            }
            try (ResultSet rs = st.executeQuery("PRAGMA user_version")) {
                if (!rs.next() || rs.getInt(1) != SCHEMA_VERSION) {
                    throw new DataException("This backup was made by another version of Garden Registry.", null);
                }
            }
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM sqlite_master WHERE type = 'table' "
                    + "AND name IN ('members', 'trees', 'waterings', 'users')")) {
                if (!rs.next() || rs.getInt(1) != 4) throw new DataException("This backup has no Garden Registry tables.", null);
            }
            try (ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM users")) {
                if (!rs.next() || rs.getInt(1) != 1) throw new DataException("This backup has no account in it.", null);
            }
        } catch (SQLException e) {
            throw error("read the backup", e);
        }
    }

    // ------------------------------------------------------------------ helpers

    /** SQLite has no DATE type: dates are kept as text yyyy-mm-dd, which also sorts and compares correctly. */
    private static String text(LocalDate date) {
        return date.toString();
    }

    private static LocalDate date(String text) {
        return LocalDate.parse(text);
    }

    private boolean deleteById(String sql, int id, String action) {
        try (Connection c = connect(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            throw error(action, e);
        }
    }

    /**
     * Turns an SQLException into a sentence for the user. SQLite result codes:
     * https://www.sqlite.org/rescode.html (the driver gives them as {@link SQLiteErrorCode}).
     */
    static DataException error(String action, SQLException e) {
        SQLiteErrorCode code = e instanceof SQLiteException se ? se.getResultCode() : null;
        String reason;
        if (code == null) {
            reason = e.getMessage();
        } else {
            reason = switch (code) {
                case SQLITE_CONSTRAINT_UNIQUE, SQLITE_CONSTRAINT_PRIMARYKEY -> "This value is already used.";
                case SQLITE_CONSTRAINT_FOREIGNKEY -> action.startsWith("delete")
                        ? "It is still used by other records (for example a member who planted trees). Delete those first."
                        : "The selected member or tree no longer exists. Refresh the list and try again.";
                case SQLITE_CONSTRAINT_CHECK, SQLITE_CONSTRAINT_NOTNULL, SQLITE_TOOBIG -> "A value is too long or out of range.";
                case SQLITE_CANTOPEN -> "The database file can't be opened. Check that its folder exists and you may write there.";
                case SQLITE_BUSY, SQLITE_LOCKED -> "The database is busy. Is Garden Registry open twice? Close the other window.";
                case SQLITE_NOTADB, SQLITE_CORRUPT -> "The database file is damaged or is not a Garden Registry database. Restore a backup.";
                case SQLITE_READONLY -> "The database file is read-only. Check its permissions.";
                default -> e.getMessage();
            };
        }
        return new DataException("Could not " + action + ": " + reason, e);
    }
}
