package kg.ec.treecommunity.model;

import java.util.List;

/**
 * Quick demo on one computer: two windows start with "--demo=host" and "--demo=guest"
 * (see demo.ps1). Each signs in to a ready-made profile, the host opens its garden and
 * the guest joins it on 127.0.0.1, so nothing has to be typed.
 */
public enum DemoMode {
    HOST("Demo Edo", "#e91e63"),
    GUEST("Demo Friend", "#42a5f5");

    /** Same password for both demo profiles, so they can also be used by hand. */
    public static final String PASSWORD = "demo1234";
    public static final String ADDRESS = "127.0.0.1";
    public static final int PORT = 4545;

    private final String profileName;
    private final String color;

    DemoMode(String profileName, String color) {
        this.profileName = profileName;
        this.color = color;
    }

    public String profileName() {
        return profileName;
    }

    /** Reads "--demo=host" / "--demo=guest" from the command line; null when the app starts normally. */
    public static DemoMode fromArgs(List<String> args) {
        for (String a : args) {
            String v = a.strip().toLowerCase(java.util.Locale.ROOT);
            if (v.equals("--demo=host") || v.equals("--demo")) return HOST;
            if (v.equals("--demo=guest")) return GUEST;
        }
        return null;
    }

    /** Signs in to this demo profile, creating it the first time. */
    public Profiles.Profile signIn(Profiles profiles) {
        return ensure(profiles, profileName, color);
    }

    /** The host's profile (created if the guest window starts first); the guest needs its room code. */
    public static Profiles.Profile hostProfile(Profiles profiles) {
        return HOST.signIn(profiles);
    }

    private static Profiles.Profile ensure(Profiles profiles, String name, String color) {
        if (!profiles.exists(name)) {
            try {
                return profiles.create(name, PASSWORD, color);
            } catch (IllegalArgumentException taken) {
                // the other window created it at the same moment: sign in below
            }
        }
        return profiles.signIn(name, PASSWORD);
    }
}
