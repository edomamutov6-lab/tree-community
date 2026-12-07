package kg.ec.treecommunity.db;

import java.sql.SQLException;

/**
 * A database error with a message that can be shown to the user as it is.
 * It is unchecked, so the business classes don't need "throws SQLException" everywhere;
 * the UI catches it and shows {@link #getMessage()}.
 */
public class DataAccessException extends RuntimeException {

    public DataAccessException(String message, Throwable cause) {
        super(message, cause);
    }

    /** Wraps an SQLException from a DAO: "Could not save the profile: ...". */
    public static DataAccessException of(String action, SQLException e) {
        return new DataAccessException("Could not " + action + ": " + Database.explain(e), e);
    }
}
