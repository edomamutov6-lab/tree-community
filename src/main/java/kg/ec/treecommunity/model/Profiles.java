package kg.ec.treecommunity.model;

import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.List;
import java.util.Locale;
import javax.crypto.SecretKeyFactory;
import javax.crypto.spec.PBEKeySpec;
import kg.ec.treecommunity.db.ProfileDao;

/**
 * Profiles (business layer): name, password, flower color and a fixed room code.
 * The rules live here; the rows are stored in PostgreSQL by {@link ProfileDao}.
 * Passwords are never stored as plain text, only as a salted PBKDF2 hash.
 * Several profiles can live in one database (handy for testing two windows).
 */
public final class Profiles {

    /** A signed-in profile. id is the primary key in the profiles table. */
    public record Profile(int id, String name, String flowerColor, String roomCode) {}

    /** Flower colors to choose from, with names for the buttons. */
    public static final String[] COLORS = {"#e91e63", "#7e57c2", "#ff7043", "#42a5f5", "#fdd835", "#26a69a"};
    public static final String[] COLOR_NAMES = {"Pink", "Purple", "Orange", "Blue", "Yellow", "Teal"};

    /** Folder of the old file-based version (0.7 and earlier); only used to import old data. */
    public static final Path DATA_DIR = Path.of(System.getProperty("user.home"), ".tree-community");

    public static final int MAX_NAME = 30;
    public static final int MIN_PASSWORD = 4;
    public static final int MAX_PASSWORD = 100;
    private static final int ITERATIONS = 65_536;

    private final ProfileDao dao;
    private final SecureRandom random = new SecureRandom();

    public Profiles(ProfileDao dao) {
        this.dao = dao;
    }

    public boolean exists(String name) {
        return name != null && dao.findByKey(key(name)).isPresent();
    }

    /** Names of all profiles, for the sign-in screen. */
    public List<String> names() {
        return dao.names();
    }

    /**
     * Creates a profile.
     *
     * @throws IllegalArgumentException with a message for the user when the input is not valid
     */
    public Profile create(String name, String password, String color) {
        String clean = validateName(name);
        validatePassword(password);
        if (!isColor(color)) throw new IllegalArgumentException("Pick a flower color.");
        if (exists(clean)) throw new IllegalArgumentException("The name \"" + clean + "\" is already taken.");

        byte[] salt = new byte[16];
        random.nextBytes(salt);
        String c = color.toLowerCase(Locale.ROOT);
        String code = "%04d".formatted(random.nextInt(10000));
        int id = dao.insert(clean, key(clean), encode(salt), encode(hash(password, salt)), c, code);
        return new Profile(id, clean, c, code);
    }

    /**
     * Checks the name and password.
     *
     * @throws IllegalArgumentException "No profile..." or "Wrong password."
     */
    public Profile signIn(String name, String password) {
        if (name == null || name.isBlank()) throw new IllegalArgumentException("Enter your name.");
        if (password == null || password.isEmpty()) throw new IllegalArgumentException("Enter your password.");
        ProfileDao.Row row = dao.findByKey(key(name))
                .orElseThrow(() -> new IllegalArgumentException("No profile with this name. Create one first."));
        byte[] salt = Base64.getDecoder().decode(row.salt());
        byte[] expected = Base64.getDecoder().decode(row.hash());
        if (!MessageDigest.isEqual(expected, hash(password, salt))) throw new IllegalArgumentException("Wrong password.");
        return new Profile(row.id(), row.name(), row.color(), row.roomCode());
    }

    public Profile changeColor(Profile p, String color) {
        if (!isColor(color)) throw new IllegalArgumentException("Pick a flower color.");
        String c = color.toLowerCase(Locale.ROOT);
        dao.updateColor(p.id(), c);
        return new Profile(p.id(), p.name(), c, p.roomCode());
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

    /** A safe file-name version of a profile name, e.g. "Edo M" -> "edo_m" (old save files used it). */
    public static String fileKey(String name) {
        return key(name).replaceAll("[^a-z0-9]", "_");
    }

    /** Lower-case name without spaces around it: "Edo" and " edo " are the same profile. */
    public static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    /** 1 to 30 characters: letters (any language), digits, space, dot, dash, underscore. */
    public static String validateName(String name) {
        String clean = name == null ? "" : name.strip();
        if (clean.isEmpty() || clean.length() > MAX_NAME) {
            throw new IllegalArgumentException("Use a name of 1 to " + MAX_NAME + " characters.");
        }
        if (!clean.matches("[\\p{L}\\p{N} ._-]+")) {
            throw new IllegalArgumentException("A name may use letters, digits, spaces and . _ - only.");
        }
        return clean;
    }

    private static void validatePassword(String password) {
        if (password == null || password.length() < MIN_PASSWORD) {
            throw new IllegalArgumentException("Password must be at least " + MIN_PASSWORD + " characters.");
        }
        if (password.length() > MAX_PASSWORD) {
            throw new IllegalArgumentException("Password must be at most " + MAX_PASSWORD + " characters.");
        }
        if (!password.strip().equals(password)) {
            throw new IllegalArgumentException("Password can't start or end with a space.");
        }
    }

    /** PBKDF2 with SHA-256, 65536 rounds: slow on purpose, so passwords are hard to guess from the hash. */
    static byte[] hash(String password, byte[] salt) {
        try {
            PBEKeySpec spec = new PBEKeySpec(password.toCharArray(), salt, ITERATIONS, 256);
            return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).getEncoded();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Password hashing is not available", e);
        }
    }

    private static String encode(byte[] bytes) {
        return Base64.getEncoder().encodeToString(bytes);
    }
}
