package kg.ec.treecommunity.ui;

import java.nio.file.Path;
import java.util.function.Consumer;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.VBox;
import kg.ec.treecommunity.db.DbConfig;

/**
 * Screen shown when the app cannot reach PostgreSQL: says what went wrong and lets the user
 * fix host, port, database, user and password. Every field is checked before connecting.
 */
public final class DatabaseSetupView {

    private DatabaseSetupView() {
    }

    /**
     * @param current   settings that were tried
     * @param error     why the connection failed (shown in red)
     * @param onConnect called with checked settings when the user presses "Connect"
     * @return the screen and the label used for status messages
     */
    public static Parent build(DbConfig current, String error, Consumer<DbConfig> onConnect) {
        Label title = new Label("Database connection");
        title.getStyleClass().add("title");
        Path source = DbConfig.sourceFile();
        Label info = new Label("Tree Community keeps profiles, gardens, chat and game results in PostgreSQL. "
                + "Settings now come from " + (source == null ? "the built-in defaults" : source) + ".");
        info.getStyleClass().add("chat-hint");
        info.setWrapText(true);

        TextField host = new TextField(current.host());
        TextField port = new TextField(String.valueOf(current.port()));
        port.setPrefColumnCount(6);
        TextField database = new TextField(current.database());
        TextField user = new TextField(current.user());
        PasswordField password = new PasswordField();
        password.setText(current.password());
        password.setPromptText("the password you chose when installing PostgreSQL");

        GridPane form = new GridPane();
        form.setHgap(8);
        form.setVgap(8);
        form.addRow(0, new Label("Host"), host);
        form.addRow(1, new Label("Port"), port);
        form.addRow(2, new Label("Database"), database);
        form.addRow(3, new Label("User"), user);
        form.addRow(4, new Label("Password"), password);

        Label status = new Label(error == null ? "" : error);
        status.setWrapText(true);
        status.getStyleClass().add("form-error");

        Button connect = new Button("Connect");
        connect.setDefaultButton(true);
        connect.setMaxWidth(Double.MAX_VALUE);
        connect.setOnAction(e -> {
            try {
                DbConfig config = DbConfig.of(host.getText(), port.getText(), database.getText(),
                        user.getText(), password.getText());
                status.setText("Connecting...");
                connect.setDisable(true);
                onConnect.accept(config);
            } catch (IllegalArgumentException ex) {
                status.setText(ex.getMessage()); // input check failed: say which field is wrong
            }
        });

        Label help = new Label("Need help? See \"PostgreSQL\" in README.md. The settings are saved to "
                + DbConfig.USER_FILE + " after a successful connection.");
        help.getStyleClass().add("chat-hint");
        help.setWrapText(true);

        VBox card = new VBox(12, title, info, form, connect, status, help);
        card.getStyleClass().add("card");
        card.setPrefWidth(460);
        VBox root = new VBox(card);
        root.setPadding(new Insets(30));
        root.setAlignment(Pos.CENTER);
        return root;
    }
}
