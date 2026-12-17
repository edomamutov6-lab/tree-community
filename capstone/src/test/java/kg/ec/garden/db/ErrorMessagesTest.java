package kg.ec.garden.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.SQLException;
import org.junit.jupiter.api.Test;
import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

/**
 * Every SQLite result code the app knows becomes a sentence for the user.
 * No database needed: the exceptions are made by hand with the code SQLite would give.
 */
class ErrorMessagesTest {

    private static String message(String action, SQLiteErrorCode code) {
        return GardenDAO.error(action, new SQLiteException("raw driver text", code)).getMessage();
    }

    @Test void messageSaysWhatFailed() {
        assertTrue(message("add the member", SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE).startsWith("Could not add the member: "));
    }

    @Test void duplicateEmail() {
        assertTrue(message("add the member", SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE).contains("email is already used"));
    }

    @Test void stillUsedOnDeleteButMissingOnInsert() {
        assertTrue(message("delete the member", SQLiteErrorCode.SQLITE_CONSTRAINT_FOREIGNKEY).contains("Delete those first"));
        assertTrue(message("add the tree", SQLiteErrorCode.SQLITE_CONSTRAINT_FOREIGNKEY).contains("no longer exists"));
    }

    @Test void valuesOutOfRange() {
        assertTrue(message("save the watering", SQLiteErrorCode.SQLITE_CONSTRAINT_CHECK).contains("out of range"));
        assertTrue(message("save the watering", SQLiteErrorCode.SQLITE_CONSTRAINT_NOTNULL).contains("out of range"));
    }

    @Test void fileProblems() {
        assertTrue(message("load the members", SQLiteErrorCode.SQLITE_CANTOPEN).contains("can't be opened"));
        assertTrue(message("load the members", SQLiteErrorCode.SQLITE_BUSY).contains("open twice"));
        assertTrue(message("load the members", SQLiteErrorCode.SQLITE_NOTADB).contains("Restore a backup"));
        assertTrue(message("add the member", SQLiteErrorCode.SQLITE_READONLY).contains("read-only"));
    }

    @Test void otherErrorsKeepTheDriverTextAndTheCause() {
        SQLException plain = new SQLException("raw driver text");
        DataException e = GardenDAO.error("load the members", plain);
        assertEquals("Could not load the members: raw driver text", e.getMessage());
        assertSame(plain, e.getCause());
    }
}
