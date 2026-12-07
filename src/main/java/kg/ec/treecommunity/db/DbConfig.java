package kg.ec.treecommunity.db;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;

/**
 * Where the PostgreSQL database is and how to log in.
 *
 * <p>The settings are read from the first of these that exists:
 * <ol>
 *   <li>{@code db.properties} in the folder the app was started from (the project folder in VS Code);</li>
 *   <li>{@code ~/.tree-community/db.properties} (the app writes it when you fix the settings on screen);</li>
 *   <li>built-in defaults: {@code jdbc:postgresql://localhost:5432/tree_community}, user and password {@code postgres}.</li>
 * </ol>
 * System properties {@code db.url}, {@code db.user} and {@code db.password} win over all of them (used by tests).
 */
public record DbConfig(String url, String user, String password) {

    public static final String DEFAULT_HOST = "localhost";
    public static final int DEFAULT_PORT = 5432;
    public static final String DEFAULT_DATABASE = "tree_community";
    public static final String DEFAULT_USER = "postgres";
    public static final String DEFAULT_PASSWORD = "postgres";

    /** db.properties next to the app (project folder). */
    public static final Path LOCAL_FILE = Path.of("db.properties");
    /** db.properties in the user's home folder; the settings screen saves here. */
    public static final Path USER_FILE = Path.of(System.getProperty("user.home"), ".tree-community", "db.properties");

    private static final String URL_PREFIX = "jdbc:postgresql://";

    public DbConfig {
        if (url == null || !url.startsWith(URL_PREFIX)) {
            throw new IllegalArgumentException("The database URL must start with " + URL_PREFIX);
        }
        if (user == null || user.isBlank()) throw new IllegalArgumentException("Enter the database user name.");
        if (password == null) password = "";
    }

    /** Builds the settings from the separate fields of the settings screen, checking each one. */
    public static DbConfig of(String host, String port, String database, String user, String password) {
        String h = host == null ? "" : host.strip();
        if (h.isEmpty() || !h.matches("[A-Za-z0-9.\\-]+")) {
            throw new IllegalArgumentException("Enter the database host, for example localhost.");
        }
        int p;
        try {
            p = Integer.parseInt(port == null ? "" : port.strip());
        } catch (NumberFormatException e) {
            throw new IllegalArgumentException("The database port must be a number, usually 5432.");
        }
        if (p < 1 || p > 65535) throw new IllegalArgumentException("The database port must be from 1 to 65535.");
        String db = database == null ? "" : database.strip();
        if (!db.matches("[A-Za-z_][A-Za-z0-9_]{0,62}")) {
            throw new IllegalArgumentException("The database name may use letters, digits and _ (for example tree_community).");
        }
        return new DbConfig(URL_PREFIX + h + ":" + p + "/" + db, user == null ? "" : user.strip(), password);
    }

    /** The default settings: a local PostgreSQL with the tree_community database. */
    public static DbConfig defaults() {
        return of(DEFAULT_HOST, String.valueOf(DEFAULT_PORT), DEFAULT_DATABASE, DEFAULT_USER, DEFAULT_PASSWORD);
    }

    /** Reads the settings (see the class comment for the order). */
    public static DbConfig load() {
        DbConfig base = defaults();
        Path file = sourceFile();
        if (file != null) base = read(file, base);
        return new DbConfig(
                System.getProperty("db.url", base.url()),
                System.getProperty("db.user", base.user()),
                System.getProperty("db.password", base.password()));
    }

    /** The file the settings come from, or null when the built-in defaults are used. */
    public static Path sourceFile() {
        if (Files.isRegularFile(LOCAL_FILE)) return LOCAL_FILE.toAbsolutePath();
        if (Files.isRegularFile(USER_FILE)) return USER_FILE;
        return null;
    }

    private static DbConfig read(Path file, DbConfig fallback) {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file)) {
            p.load(r);
        } catch (IOException e) {
            return fallback;
        }
        return new DbConfig(
                p.getProperty("db.url", fallback.url()).strip(),
                p.getProperty("db.user", fallback.user()).strip(),
                p.getProperty("db.password", fallback.password()));
    }

    /** Saves the settings to a properties file (the settings screen uses {@link #USER_FILE}). */
    public void save(Path file) throws IOException {
        Properties p = new Properties();
        p.setProperty("db.url", url);
        p.setProperty("db.user", user);
        p.setProperty("db.password", password);
        if (file.getParent() != null) Files.createDirectories(file.getParent());
        try (Writer w = Files.newBufferedWriter(file)) {
            p.store(w, "Tree Community - PostgreSQL connection");
        }
    }

    /** Host part of the URL, e.g. "localhost". */
    public String host() {
        String rest = url.substring(URL_PREFIX.length());
        int end = rest.indexOf(':') >= 0 ? rest.indexOf(':') : rest.indexOf('/');
        return end < 0 ? rest : rest.substring(0, end);
    }

    /** Port part of the URL, 5432 when it is not written. */
    public int port() {
        String rest = url.substring(URL_PREFIX.length());
        int colon = rest.indexOf(':');
        int slash = rest.indexOf('/');
        if (colon < 0 || (slash >= 0 && slash < colon)) return DEFAULT_PORT;
        try {
            return Integer.parseInt(rest.substring(colon + 1, slash < 0 ? rest.length() : slash));
        } catch (NumberFormatException e) {
            return DEFAULT_PORT;
        }
    }

    /** Database name part of the URL, e.g. "tree_community". */
    public String database() {
        String rest = url.substring(URL_PREFIX.length());
        int slash = rest.indexOf('/');
        if (slash < 0) return "";
        String db = rest.substring(slash + 1);
        int q = db.indexOf('?');
        return q < 0 ? db : db.substring(0, q);
    }

    /** Never print the password (e.g. in logs). */
    @Override public String toString() {
        return "DbConfig[" + url + ", user=" + user + "]";
    }
}
