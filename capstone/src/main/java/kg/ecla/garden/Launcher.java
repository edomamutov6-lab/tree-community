package kg.ecla.garden;

/**
 * Entry point for the single jar (java -jar garden-registry-app.jar).
 * A main class that does not extend Application lets JavaFX start from the class path.
 */
public final class Launcher {
    public static void main(String[] args) {
        GardenApp.main(args);
    }
}
