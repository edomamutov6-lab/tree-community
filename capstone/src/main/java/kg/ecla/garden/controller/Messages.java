package kg.ecla.garden.controller;

import javafx.scene.control.Alert;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import kg.ecla.garden.db.DataException;
import kg.ecla.garden.security.FieldCipher;
import kg.ecla.garden.service.ValidationException;

/** Shows results and errors in the same way on every screen. */
final class Messages {

    /** Green for "done", red for a problem (same colors as garden.css). */
    private static final String OK_STYLE = "-fx-text-fill: #2e7d32;";
    private static final String PROBLEM_STYLE = "-fx-text-fill: #c62828;";

    private Messages() {
    }

    static void ok(Label status, String text) {
        status.setStyle(OK_STYLE);
        status.setText(text);
    }

    static void problem(Label status, String text) {
        status.setStyle(PROBLEM_STYLE);
        status.setText(text);
    }

    /**
     * Wrong input -> red text under the form. Database problem -> red text and an error window.
     * The user never sees a raw exception.
     */
    static void show(Label status, RuntimeException e) {
        problem(status, e.getMessage());
        if (e instanceof DataException || e instanceof FieldCipher.CryptoException) {
            Alert alert = new Alert(Alert.AlertType.ERROR, e.getMessage());
            style(alert);
            alert.setHeaderText("Database problem");
            alert.show();
        } else if (!(e instanceof ValidationException)) {
            throw e; // a bug, not a user mistake: let it show up while testing
        }
    }

    /**
     * Asks "are you sure?" before something that can't be undone, like a delete.
     *
     * @param question what will happen, in one or two sentences
     * @return true only when the user pressed OK
     */
    static boolean confirm(String question) {
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION, question, ButtonType.OK, ButtonType.CANCEL);
        style(alert);
        alert.setHeaderText("Please confirm");
        return alert.showAndWait().filter(ButtonType.OK::equals).isPresent();
    }

    /** Gives a dialog the same look as the main window (garden.css). */
    public static void style(Alert alert) {
        var css = Messages.class.getResource("/kg/ecla/garden/garden.css");
        if (css != null) alert.getDialogPane().getStylesheets().add(css.toExternalForm());
    }
}
