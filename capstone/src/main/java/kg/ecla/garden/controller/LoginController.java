package kg.ecla.garden.controller;

import java.util.function.Consumer;
import javafx.fxml.FXML;
import javafx.scene.control.Label;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import kg.ecla.garden.security.Session;
import kg.ecla.garden.service.AuthService;

/** Login screen: nothing else of the app is created until the password is right. */
public class LoginController {

    @FXML private TextField usernameField;
    @FXML private PasswordField passwordField;
    @FXML private Label status;

    private AuthService auth;
    private Consumer<Session> onLoggedIn;

    public void init(AuthService auth, Consumer<Session> onLoggedIn, String message) {
        this.auth = auth;
        this.onLoggedIn = onLoggedIn;
        if (message != null) Messages.ok(status, message);
    }

    @FXML private void onLogin() {
        try {
            Session session = auth.login(usernameField.getText(), passwordField.getText().toCharArray());
            onLoggedIn.accept(session);
        } catch (RuntimeException e) {
            Messages.show(status, e);
        } finally {
            passwordField.clear();
            passwordField.requestFocus();
        }
    }
}
