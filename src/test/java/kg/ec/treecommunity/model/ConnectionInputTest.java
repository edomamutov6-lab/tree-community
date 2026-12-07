package kg.ec.treecommunity.model;

import static kg.ec.treecommunity.model.ProfilesTest.assertMessage;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** Start screen input checks (no database needed). */
class ConnectionInputTest {

    @Test void goodJoinInput() {
        ConnectionInput in = ConnectionInput.parse(" 192.168.1.5 ", "4545", " 0042 ", true);
        assertEquals(new ConnectionInput("192.168.1.5", 4545, "0042"), in);
    }

    @Test void hostingNeedsOnlyAPort() {
        assertEquals(5000, ConnectionInput.parse("", "5000", "", false).port());
    }

    @Test void eachMistakeHasItsOwnMessage() {
        assertMessage("Port must be a number", () -> ConnectionInput.parse("127.0.0.1", "abc", "1234", true));
        assertMessage("Port must be a number", () -> ConnectionInput.parse("127.0.0.1", "70000", "1234", true));
        assertMessage("Port must be a number", () -> ConnectionInput.parse("", "0", "", false));
        assertMessage("Enter your friend's IP", () -> ConnectionInput.parse("  ", "4545", "1234", true));
        assertMessage("not an IP address", () -> ConnectionInput.parse("192.168.1.5:4545", "4545", "1234", true));
        assertMessage("4 digits", () -> ConnectionInput.parse("127.0.0.1", "4545", "12a4", true));
        assertMessage("4 digits", () -> ConnectionInput.parse("127.0.0.1", "4545", "", true));
    }

    @Test void ipv4Check() {
        assertTrue(ConnectionInput.isIpv4("10.0.0.255"));
        assertFalse(ConnectionInput.isIpv4("10.0.0.256"));
        assertFalse(ConnectionInput.isIpv4("10.0.0"));
        assertFalse(ConnectionInput.isIpv4("10..0.1"));
    }
}
