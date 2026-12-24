package kg.ecla.garden;

import java.nio.file.Path;

/**
 * Entry point for the single jar (java -jar garden-registry-app.jar) and the installed program.
 * A main class that does not extend Application lets JavaFX start from the class path.
 * <p>
 * {@code --second} opens a second account with its own database file (second.db next to garden.db),
 * so two people can try the Friends tab in two windows on one computer.
 * {@code --db=PATH} opens any other database file.
 */
public final class Launcher {

    private Launcher() {
    }

    public static void main(String[] args) {
        chooseDatabase(args, System.getProperty("user.home"));
        GardenApp.main(args);
    }

    /** Sets -Dgarden.db from the program arguments; returns the chosen file or null for the default one. */
    static String chooseDatabase(String[] args, String home) {
        String chosen = null;
        for (String a : args) {
            if ("--second".equals(a)) chosen = Path.of(home, ".garden-registry", "second.db").toString();
            else if (a.startsWith("--db=") && a.length() > 5) chosen = a.substring(5);
        }
        if (chosen != null) System.setProperty("garden.db", chosen);
        return chosen;
    }
}
