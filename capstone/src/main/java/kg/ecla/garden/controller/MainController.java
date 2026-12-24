package kg.ecla.garden.controller;

import java.io.File;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.function.Consumer;
import javafx.fxml.FXML;
import javafx.scene.control.Alert;
import javafx.stage.FileChooser;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.HBox;
import kg.ecla.garden.security.Session;
import kg.ecla.garden.service.GardenService;

/** The window after login: seven tabs, each with its own FXML file and controller, and a Log out button. */
public class MainController {

    @FXML private TabPane tabs;
    @FXML private Tab dashboardTab;
    @FXML private Tab treesTab;
    @FXML private Tab wateringsTab;
    @FXML private Tab searchTab;
    @FXML private Tab reportsTab;
    @FXML private Label connection;
    @FXML private HBox reminder;
    @FXML private Label reminderText;

    @FXML private Label userLabel;

    private GardenService service;
    private Consumer<String> onLogout;
    private Path databaseFile;

    // controllers of the included FXML files (fx:id + "Controller")
    @FXML private DashboardController dashboardController;
    @FXML private MembersController membersController;
    @FXML private TreesController treesController;
    @FXML private WateringsController wateringsController;
    @FXML private SearchController searchController;
    @FXML private ReportsController reportsController;
    @FXML private FriendsController friendsController;
    @FXML private Tab friendsTab;

    /**
     * @param onLogout goes back to the login screen with the given message
     */
    public void init(GardenService service, String databaseFile, Session session, Consumer<String> onLogout) {
        this.service = service;
        this.onLogout = onLogout;
        userLabel.setText("Logged in as " + session.username());
        // "Water selected tree" on the Dashboard opens the Waterings form with that tree chosen
        dashboardController.setOnWater(tree -> {
            tabs.getSelectionModel().select(wateringsTab);
            wateringsController.chooseTree(tree);
        });
        wateringsController.setOnSaved(this::updateReminder);
        dashboardController.init(service);
        membersController.init(service);
        treesController.init(service);
        wateringsController.init(service);
        searchController.init(service);
        reportsController.init(service);
        friendsController.init(session.username());
        connection.setText("Database: " + databaseFile);
        this.databaseFile = Path.of(databaseFile);

        // a tab shows fresh data every time it is opened (e.g. a member added in another tab)
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            if (now == dashboardTab) dashboardController.refresh();
            else if (now == treesTab) treesController.refresh();
            else if (now == wateringsTab) wateringsController.refresh();
            else if (now == searchTab) searchController.refresh();
            else if (now == reportsTab) reportsController.refresh();
            else if (now == friendsTab) return; // nothing from the database here
            else membersController.refresh();
            updateReminder();
        });
        updateReminder();
    }

    /** Shows "N trees need water" at the top when some trees were not watered for 7 days. */
    private void updateReminder() {
        int thirsty;
        try {
            thirsty = service.thirstyTrees().size();
        } catch (RuntimeException e) {
            thirsty = 0; // the tab that failed shows the database error itself
        }
        reminderText.setText(thirsty == 1 ? "1 tree needs water" : thirsty + " trees need water");
        reminder.setVisible(thirsty > 0);
        reminder.setManaged(thirsty > 0);
    }

    /** Logout: the session and all screens with data are dropped, the login screen comes back. */
    @FXML private void onLogout() {
        if (Messages.confirm("Log out of Garden Registry?")) {
            leave("You have logged out.");
        }
    }

    /**
     * Clears every tab (tables, lists, charts, form fields) and drops the service, then goes to the login screen,
     * where the AES key is wiped. Nothing the user saw stays in memory through these screens.
     */
    private void leave(String message) {
        dashboardController.clear();
        membersController.clear();
        treesController.clear();
        wateringsController.clear();
        searchController.clear();
        reportsController.clear();
        friendsController.clear();
        service = null;
        onLogout.accept(message);
    }

    /** Database > Back up...: a full copy of the database into a file the user chooses. */
    @FXML private void onBackup() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Back up the database");
        chooser.setInitialFileName("garden-backup-" + LocalDate.now() + ".db");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Garden Registry backup", "*.db"));
        File file = chooser.showSaveDialog(tabs.getScene().getWindow());
        if (file == null) return; // Cancel
        try {
            service.backup(file.toPath());
            info("Backup saved", "The database was saved to\n" + file
                    + "\n\nEmails and locations stay encrypted in the backup. To restore it you will need your password.");
        } catch (RuntimeException e) {
            error("Backup failed", e);
        }
    }

    /** Database > Restore...: replaces all data with a backup, then asks to log in again. */
    @FXML private void onRestore() {
        FileChooser chooser = new FileChooser();
        chooser.setTitle("Restore from a backup");
        chooser.getExtensionFilters().add(new FileChooser.ExtensionFilter("Garden Registry backup", "*.db"));
        File file = chooser.showOpenDialog(tabs.getScene().getWindow());
        if (file == null) return;
        if (!Messages.confirm("Replace ALL current data with the backup " + file.getName() + "?\n\n"
                + "The current data is kept as " + databaseFile.getFileName() + ".before-restore in the same folder.")) {
            return;
        }
        try {
            service.restore(file.toPath());
            // the backup has its own account and key, so the current session can't read it: log in again
            leave("Backup restored. Log in with the password you had when the backup was made.");
        } catch (RuntimeException e) {
            error("Restore failed", e);
        }
    }

    private static void info(String header, String text) {
        Alert alert = new Alert(Alert.AlertType.INFORMATION, text);
        Messages.style(alert);
        alert.setHeaderText(header);
        alert.showAndWait();
    }

    private static void error(String header, RuntimeException e) {
        Alert alert = new Alert(Alert.AlertType.ERROR, e.getMessage());
        Messages.style(alert);
        alert.setHeaderText(header);
        alert.showAndWait();
    }

    @FXML private void onShowThirsty() {
        tabs.getSelectionModel().select(dashboardTab);
    }
}
