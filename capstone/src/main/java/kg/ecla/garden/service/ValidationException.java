package kg.ecla.garden.service;

/** Wrong user input, with a message that says which field to fix. Nothing is sent to the database. */
public class ValidationException extends RuntimeException {

    public ValidationException(String message) {
        super(message);
    }
}
