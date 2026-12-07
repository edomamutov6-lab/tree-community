package kg.ec.treecommunity.model;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Properties;
import kg.ec.treecommunity.db.ContactDao;
import kg.ec.treecommunity.db.GardenDao;
import kg.ec.treecommunity.db.ProfileDao;

/**
 * One-time move of old data (version 0.7 and earlier kept everything in ~/.tree-community/*.properties)
 * into PostgreSQL. Runs at start-up only when the profiles table is empty. Afterwards
 * profiles.properties is renamed to profiles.properties.imported, so it never runs twice.
 * Bad or missing old files are skipped: the app must start even if they are broken.
 */
public final class LegacyImport {

    private final ProfileDao profiles;
    private final ContactDao contacts;
    private final GardenDao gardens;

    public LegacyImport(ProfileDao profiles, ContactDao contacts, GardenDao gardens) {
        this.profiles = profiles;
        this.contacts = contacts;
        this.gardens = gardens;
    }

    /** Imports from ~/.tree-community. Returns how many profiles were imported. */
    public int run() {
        return run(Profiles.DATA_DIR);
    }

    public int run(Path dir) {
        Path file = dir.resolve("profiles.properties");
        if (!Files.isRegularFile(file) || !profiles.names().isEmpty()) return 0;
        Properties p = read(file);
        int imported = 0;
        for (String k : p.stringPropertyNames()) {
            if (!k.endsWith(".name")) continue;
            String key = k.substring(0, k.length() - ".name".length());
            String name = p.getProperty(k);
            String salt = p.getProperty(key + ".salt");
            String hash = p.getProperty(key + ".hash");
            String color = p.getProperty(key + ".color", Profiles.COLORS[0]).toLowerCase();
            String code = p.getProperty(key + ".code", "0000");
            if (salt == null || hash == null || !Profiles.isColor(color) || !code.matches("[0-9]{4}")) continue;
            int id = profiles.insert(name, Profiles.key(name), salt, hash, color, code);
            importContacts(dir.resolve("contacts-" + Profiles.fileKey(name) + ".properties"), id);
            importGarden(dir.resolve("garden-" + Profiles.fileKey(name) + ".properties"), id);
            imported++;
        }
        try {
            Files.move(file, dir.resolve("profiles.properties.imported"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ignored) {
            // the profiles table is not empty now, so the import will not run again anyway
        }
        return imported;
    }

    private void importContacts(Path file, int profileId) {
        if (!Files.isRegularFile(file)) return;
        Properties p = read(file);
        for (int i = Contacts.MAX - 1; i >= 0; i--) { // oldest first, so the newest ends up on top
            String name = p.getProperty(i + ".name");
            if (name == null) continue;
            try {
                String color = p.getProperty(i + ".color", "#7e57c2");
                contacts.save(profileId, new ContactDao.Row(name,
                        p.getProperty(i + ".address", "127.0.0.1"),
                        Integer.parseInt(p.getProperty(i + ".port", "4545")),
                        p.getProperty(i + ".code", ""),
                        Profiles.isColor(color) ? color.toLowerCase() : "#7e57c2",
                        Long.parseLong(p.getProperty(i + ".lastSeen", "0"))), Contacts.MAX);
            } catch (RuntimeException skip) {
                // one broken friend is not a reason to stop
            }
        }
    }

    private void importGarden(Path file, int profileId) {
        if (!Files.isRegularFile(file)) return;
        Properties p = read(file);
        try {
            TreeState t = new TreeState();
            t.restore(new GardenDao.Row(
                    Double.parseDouble(p.getProperty("health", "70")),
                    Double.parseDouble(p.getProperty("hostFlower", "70")),
                    Double.parseDouble(p.getProperty("guestFlower", "70")),
                    Integer.parseInt(p.getProperty("streak", "0")),
                    Long.parseLong(p.getProperty("lastWaterDay", "-10")),
                    Long.parseLong(p.getProperty("lastUpdate", String.valueOf(System.currentTimeMillis())))),
                    System.currentTimeMillis());
            gardens.save(profileId, t.snapshot());
        } catch (RuntimeException skip) {
            // a broken garden file: the profile starts with a fresh garden
        }
    }

    private static Properties read(Path file) {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(file)) {
            p.load(r);
        } catch (IOException ignored) {
        }
        return p;
    }
}
