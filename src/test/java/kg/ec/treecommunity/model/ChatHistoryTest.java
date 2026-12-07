package kg.ec.treecommunity.model;

import static kg.ec.treecommunity.model.ProfilesTest.assertMessage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import kg.ec.treecommunity.db.ChatDao;
import kg.ec.treecommunity.db.Database;
import kg.ec.treecommunity.db.ProfileDao;
import kg.ec.treecommunity.db.TestDb;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Chat history in PostgreSQL: saved in order, per friend, limited, validated, can be cleared. */
class ChatHistoryTest {

    private Database db;
    private ChatHistory chat;

    @BeforeEach void setUp() {
        db = TestDb.fresh();
        int edo = new Profiles(new ProfileDao(db)).create("Edo", "secret1", "#e91e63").id();
        chat = new ChatHistory(new ChatDao(db), edo);
    }

    @Test void messagesComeBackInOrderPerFriend() {
        chat.add("Ann", "Edo", "Hi Ann!", true);
        chat.add("Ann", "Ann", "  Hi Edo  ", false);
        chat.add("Bob", "Bob", "Hello", false);

        List<ChatDao.Row> ann = chat.recent("ANN");
        assertEquals(2, ann.size());
        assertEquals("Hi Ann!", ann.get(0).body());
        assertTrue(ann.get(0).mine());
        assertEquals("Hi Edo", ann.get(1).body(), "spaces around are removed");
        assertFalse(ann.get(1).mine());
        assertEquals(1, chat.recent("Bob").size());
    }

    @Test void onlyTheLastMessagesAreShown() {
        for (int i = 1; i <= ChatHistory.SHOW_LAST + 5; i++) chat.add("Ann", "Ann", "message " + i, false);
        List<ChatDao.Row> shown = chat.recent("Ann");
        assertEquals(ChatHistory.SHOW_LAST, shown.size());
        assertEquals("message " + (ChatHistory.SHOW_LAST + 5), shown.get(shown.size() - 1).body());
    }

    @Test void emptyOrTooLongMessagesAreRejected() {
        assertMessage("Type a message", () -> chat.add("Ann", "Edo", "   ", true));
        assertMessage("too long", () -> chat.add("Ann", "Edo", "x".repeat(ChatHistory.MAX_LENGTH + 1), true));
        chat.add("Ann", "Edo", "x".repeat(ChatHistory.MAX_LENGTH), true); // exactly the limit is fine
        assertEquals(1, TestDb.count(db, "SELECT COUNT(*) FROM chat_messages"));
    }

    @Test void quotesAndSqlInMessagesAreJustText() {
        String tricky = "it's ok'); DROP TABLE chat_messages; --";
        chat.add("Ann", "Edo", tricky, true);
        assertEquals(tricky, chat.recent("Ann").get(0).body());
    }

    @Test void clearDeletesOnlyThatFriend() {
        chat.add("Ann", "Edo", "one", true);
        chat.add("Ann", "Edo", "two", true);
        chat.add("Bob", "Edo", "three", true);
        assertEquals(2, chat.clear("Ann"));
        assertTrue(chat.recent("Ann").isEmpty());
        assertEquals(1, chat.recent("Bob").size());
    }
}
