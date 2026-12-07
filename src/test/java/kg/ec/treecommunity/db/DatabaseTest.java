package kg.ec.treecommunity.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

/** Schema script and connection errors. */
class DatabaseTest {

    @Test void scriptIsSplitIntoStatementsWithoutComments() {
        List<String> parts = Database.splitStatements("-- comment\nCREATE TABLE a (x INT); -- end\n\nCREATE TABLE b (y INT);\n");
        assertEquals(List.of("CREATE TABLE a (x INT)", "CREATE TABLE b (y INT)"), parts);
        assertEquals(7, Database.splitStatements(Database.readSchema()).size(), "5 tables and 2 indexes");
    }

    @Test void schemaCanRunAgainWithoutLosingData() {
        Database db = TestDb.fresh();
        new ProfileDao(db).insert("Edo", "edo", "salt", "hash", "#e91e63", "1234");
        db.start(); // the app does this at every start
        assertEquals(1, TestDb.count(db, "SELECT COUNT(*) FROM profiles"));
        assertEquals(5, TestDb.count(db, "SELECT COUNT(*) FROM information_schema.tables WHERE table_schema = 'public' "
                + "AND table_name IN ('profiles','contacts','gardens','chat_messages','game_results')"));
    }

    @Test void databaseRulesStopBadData() {
        Database db = TestDb.fresh();
        ProfileDao dao = new ProfileDao(db);
        dao.insert("Edo", "edo", "salt", "hash", "#e91e63", "1234");
        DataAccessException duplicate = assertThrows(DataAccessException.class,
                () -> dao.insert("EDO", "edo", "salt", "hash", "#e91e63", "1234"));
        assertTrue(duplicate.getMessage().contains("already exists"), duplicate.getMessage());
        assertThrows(DataAccessException.class, () -> dao.insert("Ann", "ann", "s", "h", "red", "1234"));
        assertThrows(DataAccessException.class, () -> dao.insert("Bob", "bob", "s", "h", "#e91e63", "12"));
    }

    @Test void wrongPasswordGivesAClearMessage() {
        TestDb.fresh(); // skips the test when PostgreSQL is not there at all
        DbConfig good = TestDb.config();
        Database wrong = new Database(new DbConfig(good.url(), good.user(), "definitely-wrong-password"));
        DataAccessException e = assertThrows(DataAccessException.class, wrong::start);
        assertTrue(e.getMessage().contains("user name or password"), e.getMessage());
    }

    @Test void missingDatabaseGivesAClearMessage() {
        TestDb.fresh();
        DbConfig good = TestDb.config();
        String url = good.url().substring(0, good.url().lastIndexOf('/') + 1) + "no_such_database_xyz";
        DataAccessException e = assertThrows(DataAccessException.class,
                () -> new Database(new DbConfig(url, good.user(), good.password())).start());
        assertTrue(e.getMessage().contains("CREATE DATABASE"), e.getMessage());
    }

    @Test void stoppedServerGivesAClearMessage() {
        Database nobody = new Database(new DbConfig("jdbc:postgresql://127.0.0.1:1/tree_community", "postgres", "x"));
        DataAccessException e = assertThrows(DataAccessException.class, nobody::start);
        assertTrue(e.getMessage().contains("not reachable"), e.getMessage());
    }
}
