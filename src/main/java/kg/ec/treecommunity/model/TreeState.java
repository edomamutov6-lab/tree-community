package kg.ec.treecommunity.model;

import java.io.IOException;
import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.TimeZone;

/**
 * The shared tree.
 * - Health goes from 0 (dried out) to 100 (healthy). Watering adds health, time takes it away.
 * - Each person has their own flower and can water it anytime (also a signal "I'd like to talk").
 * - The tree is shared and is watered together during a call. Flowers wither faster than the tree.
 * - Streak = how many days in a row the tree was watered. A longer streak makes the tree grow
 *   (Sprout -> Sapling -> Young tree -> Big tree). Missing a day resets the streak.
 * The host computer owns the real state and saves it to a file,
 * so the tree keeps withering even while the app is closed.
 */
public class TreeState {

    public static final double MAX = 100;
    public static final double WATER_AMOUNT = 15;
    public static final double FLOWER_WATER_AMOUNT = 25;
    /** Flowers wither this many times faster than the tree. */
    public static final double FLOWER_DECAY_FACTOR = 1.5;
    /** How fast the tree withers. 2 per minute = full to empty in about 50 minutes (good for a demo). */
    public static final double DECAY_PER_MINUTE = 2;
    /**
     * Length of one "day" for the streak. Real value is 24 hours.
     * For a class demo, change it to 60_000 (1 minute = 1 day) to show the tree growing quickly.
     */
    public static final long DAY_LENGTH_MILLIS = 24L * 60 * 60 * 1000;

    private static final String[] STAGES = {"Sprout", "Sapling", "Young tree", "Big tree"};

    /** Save file from version 0.5 and earlier (one garden per computer). */
    private static final Path OLD_SAVE_FILE = Path.of(System.getProperty("user.home"), ".tree-community.properties");

    /** Each profile has its own garden file in ~/.tree-community/. */
    private Path saveFile = OLD_SAVE_FILE;

    private double health = 70;
    private long lastUpdateMillis = System.currentTimeMillis();
    private int streak = 0;
    private long lastWaterDay = -10;
    private double hostFlower = 70;
    private double guestFlower = 70;

    public TreeState() {
    }

    /** Starts a fresh garden at a given time (used by tests to control the clock). */
    public TreeState(long nowMillis) {
        lastUpdateMillis = nowMillis;
    }

    // ------------------------------------------------------------ health

    public synchronized double getHealth() {
        return health;
    }

    public synchronized void setHealth(double value) {
        health = clamp(value);
    }

    /** Waters one person's own flower. byHost = true for the host's flower, false for the guest's. */
    public synchronized void waterFlower(boolean byHost) {
        waterFlower(byHost, System.currentTimeMillis());
    }

    public synchronized void waterFlower(boolean byHost, long now) {
        tick(now);
        if (byHost) hostFlower = clamp(hostFlower + FLOWER_WATER_AMOUNT);
        else guestFlower = clamp(guestFlower + FLOWER_WATER_AMOUNT);
    }

    /** Waters the shared tree (done together during a call). Also counts for the daily streak. */
    public synchronized void waterTree() {
        waterTree(System.currentTimeMillis());
    }

    public synchronized void waterTree(long now) {
        tick(now);
        health = clamp(health + WATER_AMOUNT);

        long today = dayNumber(now);
        if (lastWaterDay == today - 1) {
            streak++;            // watered yesterday too: streak continues
        } else if (lastWaterDay != today) {
            streak = 1;          // first water, or a day was missed
        }
        lastWaterDay = today;
    }

    /** Applies withering for the time that passed since the last update. */
    public synchronized void tick(long nowMillis) {
        double minutes = (nowMillis - lastUpdateMillis) / 60000.0;
        if (minutes > 0) {
            health = clamp(health - minutes * DECAY_PER_MINUTE);
            hostFlower = clamp(hostFlower - minutes * DECAY_PER_MINUTE * FLOWER_DECAY_FACTOR);
            guestFlower = clamp(guestFlower - minutes * DECAY_PER_MINUTE * FLOWER_DECAY_FACTOR);
            lastUpdateMillis = nowMillis;
        }
    }

    public synchronized double getHostFlower() {
        return hostFlower;
    }

    public synchronized double getGuestFlower() {
        return guestFlower;
    }

    /** Used by the guest's computer, which receives the flowers from the host. */
    public synchronized void setFlowers(double host, double guest) {
        hostFlower = clamp(host);
        guestFlower = clamp(guest);
    }

    public static String healthName(double health) {
        if (health >= 75) return "Healthy";
        if (health >= 45) return "Thirsty";
        if (health >= 15) return "Wilting";
        return "Dried out";
    }

    // ------------------------------------------------------------ streak & growth

    /** Days in a row the tree was watered (0 if a day was missed). */
    public synchronized int getStreak() {
        return getStreak(System.currentTimeMillis());
    }

    public synchronized int getStreak(long now) {
        long today = dayNumber(now);
        return lastWaterDay >= today - 1 ? streak : 0;
    }

    /** Used by the friend's computer, which receives the streak from the host. */
    public synchronized void setStreak(int value) {
        streak = Math.max(0, value);
        lastWaterDay = dayNumber(System.currentTimeMillis());
    }

    /** 0 = Sprout, 1 = Sapling, 2 = Young tree, 3 = Big tree. */
    public static int growthStage(int streak) {
        if (streak >= 7) return 3;
        if (streak >= 4) return 2;
        if (streak >= 2) return 1;
        return 0;
    }

    public static String growthName(int streak) {
        return STAGES[growthStage(streak)];
    }

    /** Day number in the computer's local time zone, so a new day starts at local midnight. */
    private static long dayNumber(long millis) {
        long local = millis + TimeZone.getDefault().getOffset(millis);
        return Math.floorDiv(local, DAY_LENGTH_MILLIS);
    }

    // ------------------------------------------------------------ saving

    /** Use the garden that belongs to this profile (the host's garden). */
    public synchronized void useProfile(String profileName) {
        saveFile = Profiles.DATA_DIR.resolve("garden-" + Profiles.fileKey(profileName) + ".properties");
    }

    public synchronized void load() {
        // reset first, so a new profile starts with a fresh garden
        health = 70;
        hostFlower = 70;
        guestFlower = 70;
        streak = 0;
        lastWaterDay = -10;
        lastUpdateMillis = System.currentTimeMillis();
        Path from = Files.exists(saveFile) ? saveFile : OLD_SAVE_FILE; // carry over the old garden once
        if (!Files.exists(from)) return;
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(from)) {
            p.load(r);
            health = clamp(Double.parseDouble(p.getProperty("health", "70")));
            lastUpdateMillis = Long.parseLong(p.getProperty("lastUpdate", String.valueOf(System.currentTimeMillis())));
            streak = Integer.parseInt(p.getProperty("streak", "0"));
            lastWaterDay = Long.parseLong(p.getProperty("lastWaterDay", "-10"));
            hostFlower = clamp(Double.parseDouble(p.getProperty("hostFlower", "70")));
            guestFlower = clamp(Double.parseDouble(p.getProperty("guestFlower", "70")));
            tick(System.currentTimeMillis()); // wither for the time the app was closed
        } catch (IOException | NumberFormatException ignored) {
        }
    }

    public synchronized void save() {
        Properties p = new Properties();
        p.setProperty("health", String.valueOf(health));
        p.setProperty("lastUpdate", String.valueOf(lastUpdateMillis));
        p.setProperty("streak", String.valueOf(streak));
        p.setProperty("lastWaterDay", String.valueOf(lastWaterDay));
        p.setProperty("hostFlower", String.valueOf(hostFlower));
        p.setProperty("guestFlower", String.valueOf(guestFlower));
        try {
            Files.createDirectories(saveFile.getParent());
        } catch (IOException ignored) {
        }
        try (Writer w = Files.newBufferedWriter(saveFile)) {
            p.store(w, "Tree Community save");
        } catch (IOException ignored) {
        }
    }

    private static double clamp(double v) {
        return Math.max(0, Math.min(MAX, v));
    }
}
