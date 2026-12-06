package kg.ec.treecommunity.model;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import java.util.Properties;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;

/**
 * Profiles saved on this computer: name, password, flower color and a fixed room code.
 * Passwords are never stored as plain text, only as a salted PBKDF2 hash.
 * Several profiles can live on one computer (handy for testing two windows).
 */
public final class Profiles {

    public record Profile(String name, String flowerColor, String roomCode) {}

    /** Flower colors to choose from, with names for the buttons. */
    public static final String[] COLORS = {"#e91e63", "#7e57c2", "#ff7043", "#42a5f5", "#fdd835", "#26a69a"};
    public static final String[] COLOR_NAMES = {"Pink", "Purple", "Orange", "Blue", "Yellow", "Teal"};

    public static final Path DATA_DIR = Path.of(System.getProperty("user.home"), ".tree-community");

    private static final int ITERATIONS = 65_536;
    private static final int MIN_PASSWORD = 4;

    private final Path file;
    private final Properties props = new Properties();
    private final SecureRandom random = new SecureRandom();

    public Profiles() {
        this(DATA_DIR);
    }

    public Profiles(Path dataDir) {
        this.file = dataDir.resolve("profiles.properties");
        load();
    }

    public synchronized boolean exists(String name) {
        return props.containsKey(key(name) + ".name");
    }

    /** Names of all profiles on this computer, for the sign-in screen. */
    public synchronized List<String> names() {
        List<String> names = new ArrayList<>();
        for (String k : props.stringPropertyNames()) {
            if (k.endsWith(".name")) names.add(props.getProperty(k));
        }
        names.sort(String.CASE_INSENSITIVE_ORDER);
        return names;
    }

    public synchronized Profile create(String name, String password, String color) throws IOException {
        String clean = validateName(name);
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new IllegalArgumentException("Password must be at least " + MIN_PASSWORD + " characters.");
        }
        if (!isColor(color)) throw new IllegalArgumentException("Pick a flower color.");
        if (exists(clean)) throw new IllegalArgumentException("The name \"" + clean + "\" is already taken on this computer.");

        byte[] salt = new byte[16];
        random.nextBytes(salt);
        String k = key(clean);
        props.setProperty(k + ".name", clean);
        props.setProperty(k + ".salt", Base64.getEncoder().encodeToString(salt));
        props.setProperty(k + ".hash", Base64.getEncoder().encodeToString(hash(password, salt)));
        props.setProperty(k + ".color", color.toLowerCase(Locale.ROOT));
        props.setProperty(k + ".code", "%04d".formatted(random.nextInt(10000)));
        save();
        return profile(k);
    }

    public synchronized Profile signIn(String name, String password) {
        String k = key(name == null ? "" : name);
        if (!props.containsKey(k + ".name")) {
            throw new IllegalArgumentException("No profile with this name. Create one first.");
        }
        byte[] salt = Base64.getDecoder().decode(props.getProperty(k + ".salt"));
        byte[] expected = Base64.getDecoder().decode(props.getProperty(k + ".hash"));
        byte[] actual = hash(password == null ? "" : password, salt);
        if (!MessageDigest.isEqual(expected, actual)) throw new IllegalArgumentException("Wrong password.");
        return profile(k);
    }

    public synchronized Profile changeColor(Profile p, String color) throws IOException {
        if (!isColor(color)) throw new IllegalArgumentException("Pick a flower color.");
        String k = key(p.name());
        props.setProperty(k + ".color", color.toLowerCase(Locale.ROOT));
        save();
        return profile(k);
    }

    public static boolean isColor(String color) {
        return color != null && color.matches("#[0-9a-fA-F]{6}");
    }

    public static String colorName(String color) {
        for (int i = 0; i < COLORS.length; i++) {
            if (COLORS[i].equalsIgnoreCase(color)) return COLOR_NAMES[i];
        }
        return "Custom";
    }

    /** A safe file-name version of a profile name, e.g. "Edo M" -> "edo_m". */
    public static String fileKey(String name) {
        return key(name).replaceAll("[^a-z0-9]", "_");
    }

    private Profile profile(String k) {
        return new Profile(props.getProperty(k + ".name"), props.getProperty(k + ".color"), props.getProperty(k + ".code"));
    }

    private static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    private static String validateName(String name) {
        String clean = name == null ? "" : name.strip();
        if (clean.isEmpty() || clean.length() > 30) throw new IllegalArgumentException("Use a name of 1 to 30 characters.");
        return clean;
    }

    private static byte[] hash(String password, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing is not available", e);
        }
    }

    private void load() {
        if (!Files.exists(file)) return;
        try (Reader r = Files.newBufferedReader(file)) {
            props.load(r);
        } catch (IOException ignored) {
        }
    }

    private void save() throws IOException {
        Files.createDirectories(file.getParent());
        try (Writer w = Files.newBufferedWriter(file)) {
            props.store(w, "Tree Community profiles (passwords are hashed)");
        }
    }
}
