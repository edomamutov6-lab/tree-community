package kg.ecla.garden.db;

/**
 * A database problem, with a message that can be shown to the user as it is
 * (for example "This email is already used by another member." instead of an SQL stack trace).
 */
public class DataException extends RuntimeException {

    public DataException(String message, Throwable cause) {
        super(message, cause);
    }
}
