package kg.ec.garden;

import java.io.IOException;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.stage.Stage;
import kg.ec.garden.controller.MainController;
import kg.ec.garden.db.DataException;
import kg.ec.garden.db.GardenDAO;
import kg.ec.garden.service.GardenService;

/**
 * Garden Registry: members of a garden community, the trees they plant and every watering.
 * Layers: FXML screens + controllers (UI) -> GardenService (checks input) -> GardenDAO (JDBC) -> PostgreSQL.
 */
public class GardenApp extends Application {

    /** Window title. */
    public static final String TITLE = "Garden Registry";

    @Override public void start(Stage stage) throws IOException {
        GardenDAO dao = GardenDAO.fromProperties();
        try {
            dao.createTables(); // also checks that the database is reachable
        } catch (DataException e) {
            showDatabaseError(dao, e);
            Platform.exit();
            return;
        }

        FXMLLoader loader = new FXMLLoader(GardenApp.class.getResource("main.fxml"));
        Scene scene = new Scene(loader.load());
        MainController main = loader.getController();
        main.init(new GardenService(dao), dao.getUrl());

        stage.setTitle(TITLE);
        stage.setScene(scene);
        stage.show();
    }

    /** Explains why the database can't be opened and where the settings are. */
    private static void showDatabaseError(GardenDAO dao, DataException e) {
        Alert alert = new Alert(Alert.AlertType.ERROR, e.getMessage()
                + "\n\nDatabase: " + dao.getUrl()
                + "\nSettings: db.properties next to pom.xml (see README.md).");
        alert.setHeaderText("Cannot open the database");
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
