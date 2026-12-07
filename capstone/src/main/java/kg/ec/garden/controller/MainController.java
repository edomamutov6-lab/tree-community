package kg.ec.garden.controller;

import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import kg.ec.garden.service.GardenService;

/** The window: five tabs, each with its own FXML file and controller. */
public class MainController {

    @FXML private TabPane tabs;
    @FXML private Tab dashboardTab;
    @FXML private Tab treesTab;
    @FXML private Tab wateringsTab;
    @FXML private Tab searchTab;
    @FXML private Label connection;

    // controllers of the included FXML files (fx:id + "Controller")
    @FXML private DashboardController dashboardController;
    @FXML private MembersController membersController;
    @FXML private TreesController treesController;
    @FXML private WateringsController wateringsController;
    @FXML private SearchController searchController;

    public void init(GardenService service, String databaseUrl) {
        dashboardController.init(service);
        membersController.init(service);
        treesController.init(service);
        wateringsController.init(service);
        searchController.init(service);
        connection.setText("Connected to " + databaseUrl);

        // a tab shows fresh data every time it is opened (e.g. a member added in another tab)
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            if (now == dashboardTab) dashboardController.refresh();
            else if (now == treesTab) treesController.refresh();
            else if (now == wateringsTab) wateringsController.refresh();
            else if (now == searchTab) searchController.refresh();
            else membersController.refresh();
        });
    }
}
