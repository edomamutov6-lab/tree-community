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
 * Layers: FXML screens + controllers (UI) -> GardenService (checks input) -> GardenDAO (JDBC) -> SQLite file.
 */
public class GardenApp extends Application {

    /** Window title. */
    public static final String TITLE = "Garden Registry";

    @Override public void start(Stage stage) throws IOException {
        GardenDAO dao;
        try {
            dao = GardenDAO.inHomeFolder();
            dao.createTables(); // also checks that the database file can be opened
        } catch (DataException e) {
            showDatabaseError(e);
            Platform.exit();
            return;
        }

        FXMLLoader loader = new FXMLLoader(GardenApp.class.getResource("main.fxml"));
        Scene scene = new Scene(loader.load());
        MainController main = loader.getController();
        main.init(new GardenService(dao), dao.getFile().toAbsolutePath().toString());

        stage.setTitle(TITLE);
        stage.setScene(scene);
        stage.show();
    }

    /** Explains why the database can't be opened and where the settings are. */
    private static void showDatabaseError(DataException e) {
        Alert alert = new Alert(Alert.AlertType.ERROR, e.getMessage()
                + "\n\nThe database file is kept in the folder " + GardenDAO.FOLDER + " in your home folder (see README.md).");
        alert.setHeaderText("Cannot open the database");
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
