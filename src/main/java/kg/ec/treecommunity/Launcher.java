package kg.ec.treecommunity;

/**
 * Entry point for the runnable jar (target/tree-community-app.jar).
 * JavaFX refuses to start from a jar whose main class extends Application when JavaFX is
 * not on the module path, so this plain class starts TreeApp instead.
 */
public final class Launcher {
    private Launcher() {
    }

    public static void main(String[] args) {
        TreeApp.main(args);
    }
}
