package kg.ecla.garden.db;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import kg.ecla.garden.model.Member;
import kg.ecla.garden.model.Tree;
import kg.ecla.garden.model.Watering;
import kg.ecla.garden.security.FieldCipher;
import kg.ecla.garden.service.GardenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Tests against a real SQLite database: a new empty file in a temporary folder for every test.
 * No server or password is needed, so these tests always run.
 */
class GardenDAOTest {

    @TempDir Path folder;
    private GardenDAO dao;
    private GardenService service;

    @BeforeEach void emptyDatabase() {
        dao = new GardenDAO(folder.resolve("test.db"));
        dao.createTables();
        service = new GardenService(dao, FieldCipher.ofKey(new byte[32]));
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
        // encrypted emails all look different, so the check is in GardenService, before the database
        var e = assertThrows(kg.ecla.garden.service.ValidationException.class, () -> service.addMember("Edo 2", "EDO@mail.kg"));
        assertTrue(e.getMessage().contains("already used by Edo"), e.getMessage());
    }

    @Test void emailAndLocationAreEncryptedInTheFile() throws Exception {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        service.addTree("Apple", "School yard", LocalDate.now(), edo);
        String fileText = new String(Files.readAllBytes(dao.getFile()), java.nio.charset.StandardCharsets.ISO_8859_1);
        assertFalse(fileText.contains("edo@mail.kg"), "email is not readable in garden.db");
        assertFalse(fileText.contains("School yard"), "location is not readable in garden.db");
        assertTrue(fileText.contains("Apple"), "species is not secret");
        assertTrue(dao.storedEmails().values().stream().allMatch(FieldCipher::isEncrypted));
        assertTrue(dao.storedLocations().values().stream().allMatch(FieldCipher::isEncrypted));
        assertEquals("edo@mail.kg", service.members().get(0).getEmail(), "decrypted for the screen");
        assertEquals("School yard", service.trees().get(0).getLocation());
    }

    @Test void plainValuesFromSampleDataGetEncrypted() throws Exception {
        String sql = Files.readString(Path.of("sample-data.sql"));
        try (var c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + dao.getFile()); var st = c.createStatement()) {
            st.executeUpdate(sql);
        }
        assertEquals(5 + 9, service.encryptPlainValues(), "5 emails and 9 locations");
        assertEquals(0, service.encryptPlainValues(), "nothing left to do the second time");
        assertEquals(5, service.members().size());
        assertEquals(3, service.searchTrees("oak park", null).size(), "search works on decrypted locations");
    }

    @Test void anotherKeyCannotReadTheData() {
        service.addMember("Edo", "edo@mail.kg");
        byte[] otherKey = new byte[32];
        otherKey[31] = 7;
        GardenService intruder = new GardenService(dao, FieldCipher.ofKey(otherKey));
        assertThrows(FieldCipher.CryptoException.class, intruder::members);
    }

    @Test void sqlTypedIntoAFormIsSavedAsPlainText() {
        String name = "Bob'); DROP TABLE members; --";
        service.addMember(name, "bob@mail.kg");
        service.addMember("Ann", "ann@mail.kg");
        assertEquals(2, service.members().size(), "the table is still there");
        assertTrue(service.members().stream().anyMatch(m -> m.getName().equals(name)), "the ? parameter keeps the text as it is");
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
        assertThrows(kg.ecla.garden.service.ValidationException.class, () -> service.deleteMember(edo), "already deleted");
    }

    @Test void createTablesTwiceKeepsData() {
        service.addMember("Edo", "edo@mail.kg");
        dao.createTables();
        assertEquals(1, service.members().size());
    }

    @Test void missingFolderAndDamagedFileGiveClearMessages() throws Exception {
        DataException missing = assertThrows(DataException.class,
                () -> new GardenDAO(folder.resolve("no-such-folder").resolve("x.db")).getAllMembers());
        assertTrue(missing.getMessage().contains("can't be opened"), missing.getMessage());
        Path notADatabase = folder.resolve("notes.db");
        Files.writeString(notADatabase, "this is a text file, not a database ".repeat(200));
        DataException damaged = assertThrows(DataException.class, () -> new GardenDAO(notADatabase).getAllMembers());
        assertTrue(damaged.getMessage().contains("damaged"), damaged.getMessage());
    }

    @Test void fileFromAnEarlyTestVersionIsExplained() throws Exception {
        Path old = folder.resolve("old.db");
        try (var c = java.sql.DriverManager.getConnection("jdbc:sqlite:" + old); var st = c.createStatement()) {
            st.execute("CREATE TABLE members (id INTEGER PRIMARY KEY, name TEXT, email TEXT UNIQUE)"); // user_version stays 0
        }
        DataException e = assertThrows(DataException.class, () -> new GardenDAO(old).createTables());
        assertTrue(e.getMessage().contains("early test version"), e.getMessage());
        dao.createTables(); // a file made by this version opens again and again
    }

    @Test void databaseFileLivesInTheHomeFolder() {
        String oldHome = System.getProperty("user.home");
        String oldChoice = System.getProperty("garden.db");
        System.setProperty("user.home", folder.toString()); // a pretend home folder
        System.clearProperty("garden.db");
        try {
            GardenDAO home = GardenDAO.inHomeFolder();
            assertEquals(folder.resolve(GardenDAO.FOLDER).resolve(GardenDAO.FILE_NAME), home.getFile());
            assertTrue(Files.isDirectory(folder.resolve(GardenDAO.FOLDER)), "the folder is created");
            home.createTables();
            assertTrue(Files.isRegularFile(home.getFile()), "the file is created on the first connection");
        } finally {
            System.setProperty("user.home", oldHome);
            if (oldChoice != null) System.setProperty("garden.db", oldChoice);
        }
    }

    @Test void accountAndLoginState() {
        assertEquals(0, dao.countUsers());
        assertEquals(null, dao.findAccount(), "no account before the first start");
        int id = dao.addUser("edo", "HASH", "SALT", "KEYSALT", 1000);
        assertEquals(1, dao.countUsers());
        kg.ecla.garden.model.UserAccount a = dao.findAccount();
        assertEquals(id, a.id());
        assertEquals("edo", a.username());
        assertEquals("HASH", a.passwordHash());
        assertEquals("SALT", a.salt());
        assertEquals("KEYSALT", a.keySalt());
        assertEquals(1000, a.iterations());
        assertEquals(0, a.failedLogins());
        assertEquals(null, a.lockedUntil());

        java.time.LocalDateTime until = java.time.LocalDateTime.of(2026, 12, 18, 10, 35, 12);
        dao.saveLoginState(id, 5, until);
        assertEquals(5, dao.findAccount().failedLogins());
        assertEquals(until, dao.findAccount().lockedUntil());
        dao.saveLoginState(id, 0, null);
        assertEquals(null, dao.findAccount().lockedUntil());
        assertThrows(DataException.class, () -> dao.addUser("edo", "H", "S", "K", 1), "user name is unique");
    }

    @Test void editMemberAndTree() {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        Member ann = service.addMember("Ann", "ann@mail.kg");
        Member renamed = service.updateMember(edo, " Eldiyar ", "ELDIYAR@mail.kg");
        assertEquals("Eldiyar", renamed.getName());
        assertEquals("eldiyar@mail.kg", service.members().stream().filter(m -> m.getId() == edo.getId()).findFirst().orElseThrow().getEmail());
        assertThrows(kg.ecla.garden.service.ValidationException.class,
                () -> service.updateMember(renamed, "Eldiyar", "ann@mail.kg"), "email of another member");
        service.updateMember(renamed, "Eldiyar", "eldiyar@mail.kg"); // keeping your own email is fine

        service.addTree("Aple", "Yard", LocalDate.now().minusDays(10), edo);
        Tree tree = service.trees().get(0);
        service.addWatering(tree, ann, LocalDate.now().minusDays(5), "2");
        service.updateTree(tree, "Apple", "School yard", LocalDate.now().minusDays(20), ann);
        Tree fixed = service.trees().get(0);
        assertEquals("Apple", fixed.getSpecies());
        assertEquals("Ann", fixed.getMemberName());
        kg.ecla.garden.service.ValidationException late = assertThrows(kg.ecla.garden.service.ValidationException.class,
                () -> service.updateTree(fixed, "Apple", "Yard", LocalDate.now().minusDays(1), ann));
        assertTrue(late.getMessage().contains("first watered"), late.getMessage());
    }

    @Test void editAndDeleteAWatering() {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        Member ann = service.addMember("Ann", "ann@mail.kg");
        service.addTree("Apple", "Yard", LocalDate.now().minusDays(10), edo);
        service.addTree("Pine", "Park", LocalDate.now().minusDays(10), ann);
        Tree apple = service.searchTrees("apple", null).get(0);
        Tree pine = service.searchTrees("pine", null).get(0);
        service.addWatering(apple, edo, LocalDate.now(), "2");
        Watering w = service.waterings(null).get(0);

        service.updateWatering(w, pine, ann, LocalDate.now().minusDays(1), "3,5");
        Watering changed = service.waterings(null).get(0);
        assertEquals(pine.getId(), changed.getTreeId());
        assertEquals("Ann", changed.getMemberName());
        assertEquals(LocalDate.now().minusDays(1), changed.getWateredOn());
        assertEquals(0, new BigDecimal("3.5").compareTo(changed.getLiters()));
        assertThrows(kg.ecla.garden.service.ValidationException.class,
                () -> service.updateWatering(changed, pine, ann, LocalDate.now().minusDays(11), "1"), "before planting");
        assertThrows(kg.ecla.garden.service.ValidationException.class,
                () -> service.updateWatering(changed, pine, ann, LocalDate.now(), "two"));

        service.deleteWatering(changed);
        assertTrue(service.waterings(null).isEmpty());
        var gone = assertThrows(kg.ecla.garden.service.ValidationException.class, () -> service.deleteWatering(changed));
        assertTrue(gone.getMessage().contains("was not found"));
        assertThrows(kg.ecla.garden.service.ValidationException.class, () -> service.updateWatering(null, pine, ann, LocalDate.now(), "1"));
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
        assertThrows(kg.ecla.garden.service.ValidationException.class, () -> service.exportCsv(List.of(), file));
    }

    @Test void reportForAPeriod() {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        Member ann = service.addMember("Ann", "ann@mail.kg");
        LocalDate today = LocalDate.now();
        service.addTree("Apple", "Yard", today.minusDays(60), edo);
        service.addTree("Pine", "Park", today.minusDays(60), ann);
        Tree apple = service.searchTrees("apple", null).get(0);
        Tree pine = service.searchTrees("pine", null).get(0);
        service.addWatering(apple, edo, today.minusDays(40), "10"); // outside the last 30 days
        service.addWatering(apple, ann, today.minusDays(3), "2.5");
        service.addWatering(pine, ann, today.minusDays(2), "4");
        service.addWatering(apple, edo, today, "1.5");

        kg.ecla.garden.model.Report r = service.report(today.minusDays(29), today);
        assertEquals(30, r.days());
        assertEquals(3, r.waterings());
        assertEquals(8.0, r.liters(), 1e-9);
        assertEquals(2, r.activeMembers());
        assertEquals(2, r.wateredTrees());
        assertEquals(List.of(new GardenDAO.Count("Ann", 6.5), new GardenDAO.Count("Edo", 1.5)), r.byMember());
        assertEquals("#" + apple.getId() + " Apple - Yard", r.byTree().get(0).label(), "4 liters each: lower id first");
        assertEquals(8.0, r.byWeek().stream().mapToDouble(GardenDAO.Count::value).sum(), 1e-9);

        kg.ecla.garden.model.Report all = service.report(today.minusDays(100), today);
        assertEquals(18.0, all.liters(), 1e-9);
        assertEquals(0, service.report(today.minusDays(500), today.minusDays(400)).waterings(), "empty period is fine");
    }

    @Test void weeksInTheReportStartOnMonday() {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        service.addTree("Apple", "Yard", LocalDate.of(2026, 1, 1), edo);
        Tree apple = service.trees().get(0);
        service.addWatering(apple, edo, LocalDate.of(2026, 12, 6), "1"); // Sunday
        service.addWatering(apple, edo, LocalDate.of(2026, 12, 7), "2"); // Monday
        service.addWatering(apple, edo, LocalDate.of(2026, 12, 13), "3"); // Sunday
        assertEquals(List.of(new GardenDAO.Count("2026-11-30", 1), new GardenDAO.Count("2026-12-07", 5)),
                dao.litersByWeek(LocalDate.of(2026, 11, 1), LocalDate.of(2026, 12, 15)));
    }

    @Test void exportReport(@TempDir Path dir) throws Exception {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        service.addTree("Apple", "Yard", LocalDate.now().minusDays(5), edo);
        service.addWatering(service.trees().get(0), edo, LocalDate.now(), "2.5");
        Path file = dir.resolve("report.csv");
        service.exportReport(service.report(LocalDate.now().minusDays(6), LocalDate.now()), file);
        String text = Files.readString(file);
        assertTrue(text.contains("Waterings,1"), text);
        assertTrue(text.contains("Liters,2.5"), text);
        assertTrue(text.contains("Edo,2.5"), text);
    }

    @Test void importMembersFromCsv(@TempDir Path dir) throws Exception {
        service.addMember("Edo", "edo@example.com");
        Path file = dir.resolve("members.csv");
        Files.writeString(file, String.join("\n",
                "\uFEFFname,email",
                "Aidana,aidana@example.com",
                "\"Bekzat, junior\",bekzat@example.com",
                "Dana,dana-at-example.com",
                "Erlan,EDO@example.com",
                "",
                "Farida;farida@example.com",
                "Gulnara,gulnara@example.com,extra",
                "Aidana again,aidana@example.com"));
        GardenService.ImportResult result = service.importMembers(file);
        assertEquals(3, result.added(), result.problems().toString());
        assertEquals(4, result.problems().size(), result.problems().toString());
        assertTrue(result.problems().get(0).startsWith("Line 4: Email must look like"), result.problems().get(0));
        assertTrue(result.problems().get(1).contains("already used"));
        assertTrue(result.problems().get(2).contains("exactly 2 values"));
        assertTrue(result.problems().get(3).startsWith("Line 9"));
        assertTrue(service.members().stream().anyMatch(m -> m.getName().equals("Bekzat, junior")));
        assertEquals(4, service.members().size());
    }

    @Test void filterByMemberOnlyAndAllWaterings() {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        Member ann = service.addMember("Ann", "ann@mail.kg");
        service.addTree("Apple", "Yard", LocalDate.now(), edo);
        service.addTree("Pine", "Park", LocalDate.now(), ann);
        service.addTree("Elm", "Gate", LocalDate.now(), ann);
        assertEquals(2, service.searchTrees("", ann).size(), "empty text + member = that member's trees");
        assertEquals(1, service.searchTrees("  ", edo).size(), "spaces count as empty text");

        Tree pine = service.searchTrees("pine", null).get(0);
        Tree elm = service.searchTrees("elm", null).get(0);
        service.addWatering(pine, edo, LocalDate.now(), "1");
        service.addWatering(elm, edo, LocalDate.now(), "2");
        assertEquals(2, service.waterings(null).size(), "null tree = all waterings");
        assertEquals(1, service.waterings(pine).size());
        assertEquals(0, BigDecimal.ZERO.compareTo(service.totalLiters(service.searchTrees("apple", null).get(0))),
                "never watered = 0 liters");
    }

    @Test void deletedTreeIsReportedAsNotFound() {
        Member edo = service.addMember("Edo", "edo@mail.kg");
        service.addTree("Apple", "Yard", LocalDate.now(), edo);
        Tree apple = service.trees().get(0);
        service.deleteTree(apple);
        kg.ecla.garden.service.ValidationException e = assertThrows(kg.ecla.garden.service.ValidationException.class,
                () -> service.deleteTree(apple));
        assertTrue(e.getMessage().contains("was not found"), e.getMessage());
    }
}
