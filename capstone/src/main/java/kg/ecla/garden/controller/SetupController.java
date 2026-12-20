package kg.ecla.garden.controller;

import java.util.function.Consumer;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import kg.ecla.garden.security.Session;
import kg.ecla.garden.service.AuthService;

/** First start: creates the account, then opens the app as that user. */
public class SetupController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private PasswordField repeatField;
    @FXML private Label status;

    private AuthService auth;
    private Consumer<Session> onCreated;

    public void init(AuthService auth, Consumer<Session> onCreated) {
        this.auth = auth;
        this.onCreated = onCreated;
    }

    @FXML private void onCreate() {
        try {
            Session session = auth.createAccount(usernameField.getText(),
                    passwordField.getText().toCharArray(), repeatField.getText().toCharArray());
            onCreated.accept(session);
        } catch (RuntimeException e) {
            Messages.show(status, e);
        } finally {
            passwordField.clear(); // don't keep the password on the screen
            repeatField.clear();
        }
    }
}
