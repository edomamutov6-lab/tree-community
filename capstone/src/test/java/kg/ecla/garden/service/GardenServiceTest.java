package kg.ecla.garden.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.time.LocalDate;
import kg.ecla.garden.db.GardenDAO;
import kg.ecla.garden.model.Member;
import kg.ecla.garden.model.Tree;
import org.junit.jupiter.api.Test;

/**
 * Input checks. These need no database: wrong input is stopped before the DAO is used
 * (the DAO here points to a file in a folder that does not exist, so any database call would fail).
 */
class GardenServiceTest {

    private final GardenService service = new GardenService(new GardenDAO(java.nio.file.Path.of("no-such-folder", "none.db")),
            kg.ecla.garden.security.FieldCipher.ofKey(new byte[32]));
    private final Member edo = new Member(1, "Edo", "edo@mail.kg", LocalDate.now());
    private final Tree apple = new Tree(1, "Apple", "Yard", LocalDate.of(2026, 5, 1), 1, "Edo");

    @Test void memberNameAndEmailAreChecked() {
        assertMessage("Name is required", () -> service.addMember("   ", "edo@mail.kg"));
        assertMessage("Name is required", () -> service.addMember(null, "edo@mail.kg"));
        assertMessage("at most 50", () -> service.addMember("x".repeat(51), "edo@mail.kg"));
        assertMessage("Email is required", () -> service.addMember("Edo", ""));
        assertMessage("name@example.com", () -> service.addMember("Edo", "edo.mail.kg"));
        assertMessage("name@example.com", () -> service.addMember("Edo", "edo@mail"));
        assertMessage("name@example.com", () -> service.addMember("Edo", "e do@mail.kg"));
    }

    @Test void treeFieldsAreChecked() {
        assertMessage("Species is required", () -> service.addTree("", "Yard", LocalDate.now(), edo));
        assertMessage("Location is required", () -> service.addTree("Apple", " ", LocalDate.now(), edo));
        assertMessage("Planting date is required", () -> service.addTree("Apple", "Yard", null, edo));
        assertMessage("in the future", () -> service.addTree("Apple", "Yard", LocalDate.now().plusDays(1), edo));
        assertMessage("who planted", () -> service.addTree("Apple", "Yard", LocalDate.now(), null));
    }

    @Test void wateringFieldsAreChecked() {
        LocalDate today = LocalDate.now();
        assertMessage("Choose a tree", () -> service.addWatering(null, edo, today, "2"));
        assertMessage("who watered", () -> service.addWatering(apple, null, today, "2"));
        assertMessage("before that", () -> service.addWatering(apple, edo, LocalDate.of(2026, 4, 30), "2"));
        assertMessage("Liters is required", () -> service.addWatering(apple, edo, today, ""));
        assertMessage("must be a number", () -> service.addWatering(apple, edo, today, "two"));
        assertMessage("more than 0", () -> service.addWatering(apple, edo, today, "0"));
        assertMessage("more than 0", () -> service.addWatering(apple, edo, today, "-1"));
        assertMessage("at most 100", () -> service.addWatering(apple, edo, today, "100.5"));
        assertMessage("one decimal", () -> service.addWatering(apple, edo, today, "2.25"));
    }

    /** The screencast shows these two sentences on screen, so they are checked word for word. */
    @Test void messagesShownInTheScreencastAreWholeSentences() {
        ValidationException email = assertThrows(ValidationException.class, () -> service.addMember("Dana", "dana.example.com"));
        assertEquals("Email must look like name@example.com.", email.getMessage());
        ValidationException liters = assertThrows(ValidationException.class,
                () -> service.addWatering(apple, edo, LocalDate.now(), "two"));
        assertEquals("Liters must be a number, for example 2.5.", liters.getMessage());
    }

    @Test void litersAcceptCommaOrDot() {
        assertEquals(new BigDecimal("2.5"), GardenService.liters("2,5"));
        assertEquals(new BigDecimal("2.5"), GardenService.liters(" 2.5 "));
        assertEquals(new BigDecimal("100"), GardenService.liters("100"));
    }

    @Test void nothingSelectedForDelete() {
        assertMessage("Select a member", () -> service.deleteMember(null));
        assertMessage("Select a tree", () -> service.deleteTree(null));
    }

    @Test void editNeedsASelectionAndValidInput() {
        assertMessage("Select a member", () -> service.updateMember(null, "Edo", "edo@mail.kg"));
        assertMessage("name@example.com", () -> service.updateMember(edo, "Edo", "not-an-email"));
        assertMessage("Name is required", () -> service.updateMember(edo, "", "edo@mail.kg"));
        assertMessage("Select a tree", () -> service.updateTree(null, "Apple", "Yard", LocalDate.now(), edo));
        assertMessage("in the future", () -> service.updateTree(apple, "Apple", "Yard", LocalDate.now().plusDays(2), edo));
    }

    @Test void csvValuesAreQuotedOnlyWhenNeeded() {
        assertEquals("Apple", GardenService.csv("Apple"));
        assertEquals("\"Yard, north\"", GardenService.csv("Yard, north"));
        assertEquals("\"the \"\"big\"\" one\"", GardenService.csv("the \"big\" one"));
    }

    @Test void reportPeriodIsChecked() {
        LocalDate today = LocalDate.now();
        assertMessage("both dates", () -> service.report(null, today));
        assertMessage("on or before", () -> service.report(today, today.minusDays(1)));
        assertMessage("two years", () -> service.report(today.minusYears(3), today));
        assertMessage("Build a report", () -> service.exportReport(null, java.nio.file.Path.of("x.csv")));
    }

    @Test void csvLinesAreSplitLikeExcel() {
        assertEquals(java.util.List.of("Edo", "edo@mail.kg"), GardenService.parseCsvLine("Edo, edo@mail.kg"));
        assertEquals(java.util.List.of("Bekzat, junior", "b@mail.kg"), GardenService.parseCsvLine("\"Bekzat, junior\",b@mail.kg"));
        assertEquals(java.util.List.of("say \"hi\"", "x"), GardenService.parseCsvLine("\"say \"\"hi\"\"\",x"));
        assertEquals(java.util.List.of("Edo", "edo@mail.kg"), GardenService.parseCsvLine("Edo;edo@mail.kg"));
    }

    @Test void missingImportFileIsExplained() {
        assertMessage("Could not read", () -> service.importMembers(java.nio.file.Path.of("no-such-file.csv")));
        assertMessage("Choose a CSV", () -> service.importMembers(null));
    }

    @Test void requiredTextIsTrimmedAndLimited() {
        assertEquals("Apple", GardenService.required("  Apple  ", "Species", 50));
        assertEquals("x".repeat(50), GardenService.required("x".repeat(50), "Species", 50), "exactly the limit is fine");
        assertMessage("Species is required", () -> GardenService.required("\t \n", "Species", 50));
    }

    @Test void datesMustBeRealisticallyInThePast() {
        assertEquals(LocalDate.now(), GardenService.pastDate(LocalDate.now(), "Date"), "today is allowed");
        assertMessage("too far in the past", () -> GardenService.pastDate(LocalDate.of(1899, 12, 31), "Date"));
    }

    @Test void numbersInReportsLookClean() {
        assertEquals("3", GardenService.number(3.0));
        assertEquals("2.5", GardenService.number(2.5));
        assertEquals("0", GardenService.number(0));
    }

    @Test void emailsAreStoredInLowerCase() {
        assertEquals("edo@mail.kg", GardenService.email("  Edo@Mail.KG "));
        assertMessage("at most 100", () -> GardenService.email("a".repeat(95) + "@mail.kg"));
    }

    @Test void smallestAndLargestLitersAreAllowed() {
        assertEquals(new BigDecimal("0.1"), GardenService.liters("0.1"));
        assertEquals(new BigDecimal("0.1"), GardenService.liters("0,1"));
        assertEquals(0, new BigDecimal("100").compareTo(GardenService.liters("100.0")), "100.0 is the same as 100");
        assertMessage("more than 0", () -> GardenService.liters("0.0"));
    }

    @Test void csvExportNeedsTreesAndAFile() {
        assertMessage("Nothing to export", () -> service.exportCsv(java.util.List.of(), java.nio.file.Path.of("x.csv")));
        assertMessage("Nothing to export", () -> service.exportCsv(null, java.nio.file.Path.of("x.csv")));
        assertMessage("Choose where", () -> service.exportCsv(java.util.List.of(apple), null));
    }

    @Test void searchTextHasALimit() {
        assertMessage("too long", () -> service.searchTrees("x".repeat(GardenService.MAX_LOCATION + 1), null));
    }

    private static void assertMessage(String part, Runnable action) {
        ValidationException e = assertThrows(ValidationException.class, action::run);
        assertTrue(e.getMessage().contains(part), "\"" + e.getMessage() + "\" should contain \"" + part + "\"");
    }
}
