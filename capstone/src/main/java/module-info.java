/**
 * Garden Registry as a Java module: which other modules it uses and what JavaFX may look into.
 * The installer and the runnable jar start the app on the class path through {@code Launcher},
 * because the SQLite driver is not a full module (it only has an automatic module name).
 */
module kg.ecla.garden {
    requires javafx.controls;
    requires javafx.fxml;
    requires java.sql;                                   // JDBC API
    requires org.xerial.sqlitejdbc;                      // SQLite driver
    requires java.desktop;                               // javax.sound for the voice call

    exports kg.ecla.garden;                              // JavaFX starts GardenApp
    opens kg.ecla.garden.model to javafx.base;           // TableView columns read the getters
    opens kg.ecla.garden.db to javafx.base;              // report rows (GardenDAO.Count) in TableViews
    opens kg.ecla.garden.controller to javafx.fxml;      // FXML fills the @FXML fields
}
