package kg.ecla.garden;

import java.io.IOException;
import java.io.UncheckedIOException;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.image.Image;
import javafx.scene.text.Font;
import javafx.stage.Stage;
import kg.ecla.garden.controller.LoginController;
import kg.ecla.garden.controller.MainController;
import kg.ecla.garden.controller.SetupController;
import kg.ecla.garden.db.DataException;
import kg.ecla.garden.db.GardenDAO;
import kg.ecla.garden.security.Session;
import kg.ecla.garden.service.AuthService;
import kg.ecla.garden.service.GardenService;

/**
 * Garden Registry: members of a garden community, the trees they plant and every watering.
 * Layers: FXML screens + controllers (UI) -> GardenService / AuthService (checks) -> GardenDAO (JDBC) -> SQLite file.
 * The window shows the first-account screen or the login screen first; the tabs are built only after a login.
 */
public class GardenApp extends Application {

    /** Window title. */
    public static final String TITLE = "Garden Registry";

    private Stage stage;
    private GardenDAO dao;
    private AuthService auth;

    @Override public void start(Stage stage) {
        this.stage = stage;
        loadFonts();
        try {
            dao = GardenDAO.inHomeFolder();
            dao.createTables(); // also checks that the database file can be opened
            auth = new AuthService(dao);
            stage.setTitle(TITLE);
            stage.getIcons().add(new Image(GardenApp.class.getResourceAsStream("garden.png")));
            if (auth.hasAccount()) showLogin(null);
            else showSetup();
            stage.show();
        } catch (DataException e) {
            showDatabaseError(e);
            Platform.exit();
        }
    }

    /** Manrope (SIL Open Font License, fonts/OFL.txt) is packed in the jar, so the app looks the same on every PC. */
    private static void loadFonts() {
        for (String face : new String[] {"Regular", "SemiBold", "Bold", "ExtraBold"}) {
            try (var in = GardenApp.class.getResourceAsStream("fonts/Manrope-" + face + ".ttf")) {
                if (in != null) Font.loadFont(in, 13);
            } catch (IOException e) {
                // no font: JavaFX uses the system font, the app still works
            }
        }
    }

    /** First start: create the account. */
    private void showSetup() {
        FXMLLoader loader = loader("setup.fxml");
        Parent root = load(loader);
        loader.<SetupController>getController().init(auth, this::showMain);
        show(root);
    }

    /** Login screen; message is shown under the form (for example after logout). */
    private void showLogin(String message) {
        FXMLLoader loader = loader("login.fxml");
        Parent root = load(loader);
        loader.<LoginController>getController().init(auth, this::showMain, message);
        show(root);
        stage.setTitle(TITLE);
    }

    /** After a login: the tabs, built fresh for this session. Logout drops them and goes back to the login screen. */
    private void showMain(Session session) {
        FXMLLoader loader = loader("main.fxml");
        Parent root = load(loader);
        MainController main = loader.getController();
        GardenService service = new GardenService(dao, session.cipher());
        service.encryptPlainValues(); // rows added outside the app (sample-data.sql) get encrypted now
        main.init(service, dao.getFile().toAbsolutePath().toString(), session, message -> {
            session.end(); // wipe the AES key
            showLogin(message);
        });
        show(root);
        stage.setTitle(TITLE + " - " + session.username());
    }

    /** Puts a screen into the window, sized to fit it and in the middle of the screen. */
    private void show(Parent root) {
        stage.setScene(new Scene(root));
        stage.sizeToScene();
        stage.centerOnScreen();
    }

    private static FXMLLoader loader(String fxml) {
        return new FXMLLoader(GardenApp.class.getResource(fxml));
    }

    private static Parent load(FXMLLoader loader) {
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Could not load " + loader.getLocation(), e);
        }
    }

    /** Explains why the database can't be opened and where the file is. */
    private static void showDatabaseError(DataException e) {
        Alert alert = new Alert(Alert.AlertType.ERROR, e.getMessage()
                + "\n\nThe database file is kept in the folder " + GardenDAO.FOLDER + " in your home folder (see README.md).");
        alert.getDialogPane().getStylesheets().add(GardenApp.class.getResource("garden.css").toExternalForm());
        alert.setHeaderText("Cannot open the database");
        alert.showAndWait();
    }

    public static void main(String[] args) {
        launch(args);
    }
}
