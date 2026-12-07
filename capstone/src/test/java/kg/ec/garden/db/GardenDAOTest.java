package kg.ec.garden.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.List;
import kg.ec.garden.model.Member;
import kg.ec.garden.model.Tree;
import kg.ec.garden.model.Watering;
import kg.ec.garden.service.GardenService;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests against a real PostgreSQL database "garden_registry_test" (emptied before each test).
 * Without PostgreSQL these tests are skipped. Other settings: -Dtest.db.url=... -Dtest.db.password=...
 */
class GardenDAOTest {

    private static final String URL = System.getProperty("test.db.url", "jdbc:postgresql://localhost:5432/garden_registry_test");
    private static final String USER = System.getProperty("test.db.user", "postgres");
    private static final String PASSWORD = System.getProperty("test.db.password", "postgres");

    private GardenDAO dao;
    private GardenService service;

    @BeforeEach void emptyDatabase() {
        dao = new GardenDAO(URL, USER, PASSWORD);
        try {
            dao.createTables();
        } catch (DataException e) {
            Assumptions.abort("No test database: " + e.getMessage());
        }
        try (Connection c = DriverManager.getConnection(URL, USER, PASSWORD); Statement st = c.createStatement()) {
            st.execute("TRUNCATE waterings, trees, members RESTART IDENTITY");
        } catch (SQLException e) {
            throw new IllegalStateException(e);
        }
        service = new GardenService(dao);
    }

    @Test void addAndListMembers() {
        service.addMember("Edo", "Edo@Mail.kg");
        service.addMember("ann", "ann@mail.kg");
        List<Member> all = service.members();
        assertEquals(2, all.size());
        assertEquals("ann", all.get(0).getName(), "sorted A to Z");
        assertEquals("edo@mail.kg", all.get(1).getEmail(), "email saved in lower case");
        assertEquals(LocalDate.now(), all.get(1).getJoinedOn());
    }

    @Test void sameEmailTwiceGivesAClearMessage() {
        service.addMember("Edo", "edo@mail.kg");
        DataException e = assertThrows(DataException.class, () -> service.addMember("Edo 2", "EDO@mail.kg"));
        assertTrue(e.getMessage().contains("already used"), e.getMessage());
    }

    @Test void treesWateringsAndTotals() {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        Member ann = service.addMember("Ann", "ann@mail.kg");
        int appleId = service.addTree("Apple", "School yard", LocalDate.now().minusDays(10), edo);
        service.addTree("Pine", "Park", LocalDate.now().minusDays(5), ann);
        Tree apple = service.trees().stream().filter(t -> t.getId() == appleId).findFirst().orElseThrow();
        assertEquals("Edo", apple.getMemberName());

        service.addWatering(apple, ann, LocalDate.now(), "2,5");
        service.addWatering(apple, edo, LocalDate.now().minusDays(1), "1");
        List<Watering> history = service.waterings(apple);
        assertEquals(2, history.size());
        assertEquals("Ann", history.get(0).getMemberName(), "newest first");
        assertEquals(0, new BigDecimal("3.5").compareTo(service.totalLiters(apple)));
        assertEquals(2, service.waterings(null).size());
    }

    @Test void searchByTextAndMember() {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        Member ann = service.addMember("Ann", "ann@mail.kg");
        service.addTree("Apple", "School yard", LocalDate.now(), edo);
        service.addTree("Pine", "Park", LocalDate.now(), ann);
        service.addTree("Apricot", "Park", LocalDate.now(), ann);

        assertEquals(3, service.searchTrees("", null).size());
        assertEquals(2, service.searchTrees("AP", null).size(), "Apple and Apricot, any case");
        assertEquals(2, service.searchTrees("park", null).size(), "matches the location too");
        assertEquals(1, service.searchTrees("ap", ann).size());
        assertEquals(0, service.searchTrees("100%", null).size(), "% is plain text, not a wildcard");
        assertEquals(0, service.searchTrees("x' OR '1'='1", null).size(), "SQL in the search box is just text");
    }

    @Test void deleteRules() {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        Member ann = service.addMember("Ann", "ann@mail.kg");
        service.addTree("Apple", "Yard", LocalDate.now(), edo);
        Tree apple = service.trees().get(0);
        service.addWatering(apple, ann, LocalDate.now(), "2");

        DataException stillUsed = assertThrows(DataException.class, () -> service.deleteMember(edo));
        assertTrue(stillUsed.getMessage().contains("Delete those first"), stillUsed.getMessage());

        service.deleteTree(apple); // its watering goes too
        assertTrue(service.waterings(null).isEmpty());
        service.deleteMember(edo);
        assertFalse(service.members().stream().anyMatch(m -> m.getId() == edo.getId()));
        assertThrows(kg.ec.garden.service.ValidationException.class, () -> service.deleteMember(edo), "already deleted");
    }

    @Test void createTablesTwiceKeepsData() {
        service.addMember("Edo", "edo@mail.kg");
        dao.createTables();
        assertEquals(1, service.members().size());
    }

    @Test void wrongPasswordAndStoppedServerGiveClearMessages() {
        DataException wrong = assertThrows(DataException.class,
                () -> new GardenDAO(URL, USER, "wrong-password").getAllMembers());
        assertTrue(wrong.getMessage().contains("user name or password"), wrong.getMessage());
        DataException down = assertThrows(DataException.class,
                () -> new GardenDAO("jdbc:postgresql://127.0.0.1:1/x", USER, PASSWORD).getAllMembers());
        assertTrue(down.getMessage().contains("not reachable"), down.getMessage());
    }

    @Test void editMemberAndTree() {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        Member ann = service.addMember("Ann", "ann@mail.kg");
        Member renamed = service.updateMember(edo, " Eldiyar ", "ELDIYAR@mail.kg");
        assertEquals("Eldiyar", renamed.getName());
        assertEquals("eldiyar@mail.kg", service.members().stream().filter(m -> m.getId() == edo.getId()).findFirst().orElseThrow().getEmail());
        assertThrows(DataException.class, () -> service.updateMember(renamed, "Eldiyar", "ann@mail.kg"), "email of another member");

        service.addTree("Aple", "Yard", LocalDate.now().minusDays(10), edo);
        Tree tree = service.trees().get(0);
        service.addWatering(tree, ann, LocalDate.now().minusDays(5), "2");
        service.updateTree(tree, "Apple", "School yard", LocalDate.now().minusDays(20), ann);
        Tree fixed = service.trees().get(0);
        assertEquals("Apple", fixed.getSpecies());
        assertEquals("Ann", fixed.getMemberName());
        kg.ec.garden.service.ValidationException late = assertThrows(kg.ec.garden.service.ValidationException.class,
                () -> service.updateTree(fixed, "Apple", "Yard", LocalDate.now().minusDays(1), ann));
        assertTrue(late.getMessage().contains("first watered"), late.getMessage());
    }

    @Test void dashboardNumbers() {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        Member ann = service.addMember("Ann", "ann@mail.kg");
        service.addTree("Apple", "Yard", LocalDate.now().minusDays(30), edo);
        service.addTree("Apple", "Park", LocalDate.now().minusDays(30), ann);
        service.addTree("Pine", "Park", LocalDate.now(), ann);
        Tree yardApple = service.searchTrees("yard", null).get(0);
        service.addWatering(yardApple, ann, LocalDate.now(), "3");
        service.addWatering(yardApple, edo, LocalDate.now(), "1.5");

        double[] totals = service.totals();
        assertEquals(2, totals[0]);
        assertEquals(3, totals[1]);
        assertEquals(2, totals[2]);
        assertEquals(4.5, totals[3], 1e-9);
        assertEquals(List.of(new GardenDAO.Count("Apple", 2), new GardenDAO.Count("Pine", 1)), service.treesBySpecies());
        assertEquals(List.of(new GardenDAO.Count("Ann", 3), new GardenDAO.Count("Edo", 1.5)), service.litersByMember());

        List<Tree> thirsty = service.thirstyTrees(); // the park apple: planted 30 days ago, never watered
        assertEquals(1, thirsty.size());
        assertEquals("Park", thirsty.get(0).getLocation());
    }

    @Test void exportCsv(@TempDir Path dir) throws Exception {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        service.addTree("Apple", "Yard, \"north\" side", LocalDate.of(2026, 9, 1), edo);
        Tree apple = service.trees().get(0);
        service.addWatering(apple, edo, LocalDate.of(2026, 9, 2), "2.5");
        Path file = dir.resolve("trees.csv");
        service.exportCsv(service.trees(), file);
        List<String> lines = Files.readAllLines(file);
        assertEquals("\uFEFFID,Species,Location,Planted on,Planted by,Liters total", lines.get(0));
        assertEquals(apple.getId() + ",Apple,\"Yard, \"\"north\"\" side\",2026-09-01,Edo,2.5", lines.get(1));
        assertThrows(kg.ec.garden.service.ValidationException.class, () -> service.exportCsv(List.of(), file));
    }
}
