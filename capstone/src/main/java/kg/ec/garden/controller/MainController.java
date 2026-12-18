package kg.ec.garden.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.HBox;
import kg.ec.garden.security.Session;
import kg.ec.garden.service.GardenService;

/** The window after login: six tabs, each with its own FXML file and controller, and a Log out button. */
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
    private Runnable onLogout;

    // controllers of the included FXML files (fx:id + "Controller")
    @FXML private DashboardController dashboardController;
    @FXML private MembersController membersController;
    @FXML private TreesController treesController;
    @FXML private WateringsController wateringsController;
    @FXML private SearchController searchController;
    @FXML private ReportsController reportsController;

    public void init(GardenService service, String databaseFile, Session session, Runnable onLogout) {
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
        connection.setText("Database: " + databaseFile);

        // a tab shows fresh data every time it is opened (e.g. a member added in another tab)
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            if (now == dashboardTab) dashboardController.refresh();
            else if (now == treesTab) treesController.refresh();
            else if (now == wateringsTab) wateringsController.refresh();
            else if (now == searchTab) searchController.refresh();
            else if (now == reportsTab) reportsController.refresh();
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
            onLogout.run();
        }
    }

    @FXML private void onShowThirsty() {
        tabs.getSelectionModel().select(dashboardTab);
    }
}
