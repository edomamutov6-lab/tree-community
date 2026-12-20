package kg.ecla.garden.service;

import java.io.IOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import kg.ecla.garden.db.GardenDAO;
import kg.ecla.garden.model.Member;
import kg.ecla.garden.model.Report;
import kg.ecla.garden.model.Tree;
import kg.ecla.garden.model.Watering;
import kg.ecla.garden.security.FieldCipher;

/**
 * Business layer between the screens and the database: checks every input first,
 * and only correct data goes to {@link GardenDAO}.
 * Throws {@link ValidationException} for wrong input and {@code DataException} for database problems.
 */
public class GardenService {

    public static final int MAX_NAME = 50;
    public static final int MAX_EMAIL = 100;
    public static final int MAX_SPECIES = 50;
    public static final int MAX_LOCATION = 100;
    public static final BigDecimal MAX_LITERS = new BigDecimal("100");

    /** Simple email check: something@something.domain, no spaces. */
    private static final String EMAIL = "[^@\\s]+@[^@\\s]+\\.[A-Za-z]{2,}";

    /** Column names, also used as AES-GCM associated data. */
    static final String EMAIL_COLUMN = "members.email";
    static final String LOCATION_COLUMN = "trees.location";

    private final GardenDAO dao;
    private final FieldCipher cipher;

    /**
     * @param cipher the AES-GCM key of the logged-in user: emails and locations are encrypted with it
     *               before they reach the DAO, and decrypted after they come back
     */
    public GardenService(GardenDAO dao, FieldCipher cipher) {
        this.dao = dao;
        this.cipher = cipher;
    }

    // ------------------------------------------------------------------ members

    public Member addMember(String name, String email) {
        String n = required(name, "Name", MAX_NAME);
        String e = email(email);
        checkEmailFree(e, 0);
        int id = dao.addMember(n, cipher.encrypt(e, EMAIL_COLUMN));
        return new Member(id, n, e, LocalDate.now());
    }

    /** Saves a new name and email for an existing member. */
    public Member updateMember(Member m, String name, String email) {
        if (m == null) throw new ValidationException("Select a member in the list first.");
        String n = required(name, "Name", MAX_NAME);
        String e = email(email);
        checkEmailFree(e, m.getId());
        if (!dao.updateMember(m.getId(), n, cipher.encrypt(e, EMAIL_COLUMN))) throw new ValidationException("Member #" + m.getId() + " was not found. Refresh the list.");
        return new Member(m.getId(), n, e, m.getJoinedOn());
    }

    /** All members with their emails decrypted. */
    public List<Member> members() {
        List<Member> list = new ArrayList<>();
        for (Member m : dao.getAllMembers()) {
            list.add(new Member(m.getId(), m.getName(), cipher.decrypt(m.getEmail(), EMAIL_COLUMN), m.getJoinedOn()));
        }
        return list;
    }

    /**
     * One email = one member. The database can't check this (every encryption of the same email looks different),
     * so it is checked here on the decrypted emails. exceptId = the member being edited (0 for a new one).
     */
    private void checkEmailFree(String email, int exceptId) {
        for (Member m : members()) {
            if (m.getId() != exceptId && m.getEmail().equals(email)) {
                throw new ValidationException("This email is already used by " + m.getName() + ".");
            }
        }
    }

    public void deleteMember(Member m) {
        if (m == null) throw new ValidationException("Select a member in the list first.");
        if (!dao.deleteMember(m.getId())) throw new ValidationException("Member #" + m.getId() + " was not found. Refresh the list.");
    }

    // ------------------------------------------------------------------ trees

    public int addTree(String species, String location, LocalDate plantedOn, Member plantedBy) {
        String s = required(species, "Species", MAX_SPECIES);
        String l = required(location, "Location", MAX_LOCATION);
        LocalDate d = pastDate(plantedOn, "Planting date");
        if (plantedBy == null) throw new ValidationException("Choose who planted the tree.");
        return dao.addTree(s, cipher.encrypt(l, LOCATION_COLUMN), d, plantedBy.getId());
    }

    /** Saves changes to an existing tree. The new planting date can't be after its first watering. */
    public void updateTree(Tree t, String species, String location, LocalDate plantedOn, Member plantedBy) {
        if (t == null) throw new ValidationException("Select a tree in the list first.");
        String s = required(species, "Species", MAX_SPECIES);
        String l = required(location, "Location", MAX_LOCATION);
        LocalDate d = pastDate(plantedOn, "Planting date");
        if (plantedBy == null) throw new ValidationException("Choose who planted the tree.");
        LocalDate first = dao.firstWatering(t.getId());
        if (first != null && d.isAfter(first)) {
            throw new ValidationException("This tree was first watered on " + first + ", so it was planted on that day or earlier.");
        }
        if (!dao.updateTree(t.getId(), s, cipher.encrypt(l, LOCATION_COLUMN), d, plantedBy.getId())) {
            throw new ValidationException("Tree #" + t.getId() + " was not found. Refresh the list.");
        }
    }

    public List<Tree> trees() {
        return open(dao.getAllTrees());
    }

    /** text may be empty (all trees); plantedBy null = anyone. */
    public List<Tree> searchTrees(String text, Member plantedBy) {
        String t = text == null ? "" : text.strip();
        if (t.length() > MAX_LOCATION) throw new ValidationException("Search text is too long.");
        String find = t.toLowerCase();
        List<Tree> found = new ArrayList<>();
        // the location is encrypted, so SQL can't search it: the member filter is SQL, the text is matched here
        for (Tree tree : open(dao.getTrees(plantedBy == null ? 0 : plantedBy.getId()))) {
            if (tree.getSpecies().toLowerCase().contains(find) || tree.getLocation().toLowerCase().contains(find)) {
                found.add(tree);
            }
        }
        return found;
    }

    public void deleteTree(Tree t) {
        if (t == null) throw new ValidationException("Select a tree in the list first.");
        if (!dao.deleteTree(t.getId())) throw new ValidationException("Tree #" + t.getId() + " was not found. Refresh the list.");
    }

    // ------------------------------------------------------------------ waterings

    /** liters is the text from the form, e.g. "2.5" or "2,5". */
    public int addWatering(Tree tree, Member member, LocalDate wateredOn, String liters) {
        if (tree == null) throw new ValidationException("Choose a tree.");
        if (member == null) throw new ValidationException("Choose who watered it.");
        LocalDate d = pastDate(wateredOn, "Watering date");
        if (d.isBefore(tree.getPlantedOn())) {
            throw new ValidationException("The tree was planted on " + tree.getPlantedOn() + ", it can't be watered before that.");
        }
        return dao.addWatering(tree.getId(), member.getId(), d, liters(liters));
    }

    /** Saves changes to a watering, with the same checks as a new one. */
    public void updateWatering(Watering w, Tree tree, Member member, LocalDate wateredOn, String liters) {
        if (w == null) throw new ValidationException("Select a watering in the list first.");
        if (tree == null) throw new ValidationException("Choose a tree.");
        if (member == null) throw new ValidationException("Choose who watered it.");
        LocalDate d = pastDate(wateredOn, "Watering date");
        if (d.isBefore(tree.getPlantedOn())) {
            throw new ValidationException("The tree was planted on " + tree.getPlantedOn() + ", it can't be watered before that.");
        }
        if (!dao.updateWatering(w.getId(), tree.getId(), member.getId(), d, liters(liters))) {
            throw new ValidationException("Watering #" + w.getId() + " was not found. Refresh the list.");
        }
    }

    public void deleteWatering(Watering w) {
        if (w == null) throw new ValidationException("Select a watering in the list first.");
        if (!dao.deleteWatering(w.getId())) throw new ValidationException("Watering #" + w.getId() + " was not found. Refresh the list.");
    }

    public List<Watering> waterings(Tree tree) {
        return dao.getWaterings(tree == null ? 0 : tree.getId());
    }

    public BigDecimal totalLiters(Tree tree) {
        return tree == null ? BigDecimal.ZERO : dao.totalLiters(tree.getId());
    }

    // ------------------------------------------------------------------ dashboard and export

    /** Members, trees, waterings, liters. */
    public double[] totals() {
        return dao.totals();
    }

    public List<GardenDAO.Count> treesBySpecies() {
        return dao.treesBySpecies();
    }

    public List<GardenDAO.Count> litersByMember() {
        return dao.litersByMember();
    }

    /** Trees not watered for a week (or never): the "needs water" list. */
    public List<Tree> thirstyTrees() {
        return open(dao.thirstyTrees(7));
    }

    /**
     * Writes trees to a CSV file (opens in Excel). Values with commas or quotes are quoted.
     *
     * @throws ValidationException when there is nothing to export or the file can't be written
     */
    public void exportCsv(List<Tree> trees, Path file) {
        if (trees == null || trees.isEmpty()) throw new ValidationException("Nothing to export: search for some trees first.");
        if (file == null) throw new ValidationException("Choose where to save the file.");
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write('\uFEFF'); // lets Excel see that the file is UTF-8
            w.write("ID,Species,Location,Planted on,Planted by,Liters total\r\n");
            for (Tree t : trees) {
                w.write(t.getId() + "," + csv(t.getSpecies()) + "," + csv(t.getLocation()) + "," + t.getPlantedOn()
                        + "," + csv(t.getMemberName()) + "," + totalLiters(t).stripTrailingZeros().toPlainString() + "\r\n");
            }
        } catch (IOException e) {
            throw new ValidationException("Could not save the file: " + e.getMessage());
        }
    }

    static String csv(String value) {
        if (value.contains(",") || value.contains("\"") || value.contains("\n")) {
            return "\"" + value.replace("\"", "\"\"") + "\"";
        }
        return value;
    }

    // ------------------------------------------------------------------ reports

    /** Longest period for one report: two years. */
    public static final int MAX_REPORT_DAYS = 731;

    /**
     * Builds the watering report for the period from..to (both included).
     *
     * @throws ValidationException when a date is missing, "from" is after "to", or the period is too long
     */
    public Report report(LocalDate from, LocalDate to) {
        if (from == null || to == null) throw new ValidationException("Choose both dates of the period.");
        if (from.isAfter(to)) throw new ValidationException("\"From\" must be on or before \"To\".");
        if (to.toEpochDay() - from.toEpochDay() + 1 > MAX_REPORT_DAYS) {
            throw new ValidationException("The period can be at most two years.");
        }
        double[] t = dao.periodTotals(from, to);
        return new Report(from, to, (int) t[0], t[1], (int) t[2], (int) t[3],
                dao.litersByWeek(from, to), dao.litersByMember(from, to), litersByTree(from, to));
    }

    /** Liters per tree with a readable label "#3 Apple - Park" (the location is decrypted here). */
    private List<GardenDAO.Count> litersByTree(LocalDate from, LocalDate to) {
        List<GardenDAO.Count> list = new ArrayList<>();
        for (GardenDAO.TreeLiters t : dao.litersByTree(from, to)) {
            String label = "#" + t.treeId() + " " + t.species() + " - " + cipher.decrypt(t.location(), LOCATION_COLUMN);
            list.add(new GardenDAO.Count(label, t.liters()));
        }
        return list;
    }

    /** Writes the report as a CSV file: a summary block, then liters per member and per tree. */
    public void exportReport(Report r, Path file) {
        if (r == null) throw new ValidationException("Build a report first.");
        if (file == null) throw new ValidationException("Choose where to save the file.");
        try (Writer w = Files.newBufferedWriter(file, StandardCharsets.UTF_8)) {
            w.write('\uFEFF');
            w.write("Garden Registry - watering report\r\n");
            w.write("Period," + r.from() + "," + r.to() + "\r\n");
            w.write("Waterings," + r.waterings() + "\r\n");
            w.write("Liters," + number(r.liters()) + "\r\n");
            w.write("Liters per day," + number(Math.round(r.litersPerDay() * 10) / 10.0) + "\r\n");
            w.write("Members who watered," + r.activeMembers() + "\r\n");
            w.write("Trees watered," + r.wateredTrees() + "\r\n\r\n");
            w.write("Member,Liters\r\n");
            for (GardenDAO.Count c : r.byMember()) w.write(csv(c.label()) + "," + number(c.value()) + "\r\n");
            w.write("\r\nTree,Liters\r\n");
            for (GardenDAO.Count c : r.byTree()) w.write(csv(c.label()) + "," + number(c.value()) + "\r\n");
        } catch (IOException e) {
            throw new ValidationException("Could not save the file: " + e.getMessage());
        }
    }

    /** 3.0 -> "3", 2.5 -> "2.5". */
    static String number(double value) {
        return value == Math.rint(value) ? String.valueOf((long) value) : String.valueOf(value);
    }

    // ------------------------------------------------------------------ import

    /** Result of a CSV import: how many members were added, and one line of text per skipped row. */
    public record ImportResult(int added, List<String> problems) {}

    /** Most rows one import may have. */
    public static final int MAX_IMPORT_ROWS = 1000;

    /**
     * Adds members from a CSV file with two columns: name,email (a header line "name,email" is allowed).
     * Every row is checked like the form; a wrong row is skipped and explained, the others are still added.
     */
    public ImportResult importMembers(Path file) {
        if (file == null) throw new ValidationException("Choose a CSV file.");
        List<String> lines;
        try {
            lines = Files.readAllLines(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new ValidationException("Could not read the file: " + e.getMessage());
        }
        if (lines.size() > MAX_IMPORT_ROWS + 1) throw new ValidationException("The file has more than " + MAX_IMPORT_ROWS + " rows.");
        int added = 0;
        List<String> problems = new ArrayList<>();
        List<String> seen = new ArrayList<>();
        for (int i = 0; i < lines.size(); i++) {
            String line = i == 0 ? lines.get(i).replace("\uFEFF", "") : lines.get(i);
            if (line.isBlank()) continue;
            if (i == 0 && line.strip().toLowerCase().replace(" ", "").startsWith("name,email")) continue; // header
            List<String> cells = parseCsvLine(line);
            String where = "Line " + (i + 1) + ": ";
            if (cells.size() != 2) {
                problems.add(where + "needs exactly 2 values (name,email), found " + cells.size() + ".");
                continue;
            }
            try {
                String email = email(cells.get(1));
                if (seen.contains(email) || members().stream().anyMatch(m -> m.getEmail().equals(email))) {
                    problems.add(where + email + " is already used.");
                    continue;
                }
                addMember(cells.get(0), email);
                seen.add(email);
                added++;
            } catch (ValidationException e) {
                problems.add(where + e.getMessage());
            }
        }
        return new ImportResult(added, problems);
    }

    /** Splits one CSV line: commas separate values, "quoted, values" may contain commas and "" for a quote. */
    static List<String> parseCsvLine(String line) {
        List<String> cells = new ArrayList<>();
        StringBuilder cell = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < line.length(); i++) {
            char ch = line.charAt(i);
            if (quoted) {
                if (ch == '"' && i + 1 < line.length() && line.charAt(i + 1) == '"') {
                    cell.append('"');
                    i++;
                } else if (ch == '"') {
                    quoted = false;
                } else {
                    cell.append(ch);
                }
            } else if (ch == '"') {
                quoted = true;
            } else if (ch == ',' || ch == ';') { // Excel in some languages saves with ;
                cells.add(cell.toString().strip());
                cell.setLength(0);
            } else {
                cell.append(ch);
            }
        }
        cells.add(cell.toString().strip());
        return cells;
    }

    // ------------------------------------------------------------------ backup and restore

    /** Saves a copy of the whole database to a file the user chose. */
    public void backup(Path target) {
        if (target == null) throw new ValidationException("Choose where to save the backup.");
        if (sameFile(target, dao.getFile())) throw new ValidationException("Choose another file: this is the database itself.");
        dao.backupTo(target);
    }

    /**
     * Replaces all data with a backup. Afterwards the user must log in again, with the password of the
     * account in that backup (its emails and locations are encrypted with that password's key).
     */
    public void restore(Path backup) {
        if (backup == null) throw new ValidationException("Choose a backup file.");
        if (!Files.isRegularFile(backup)) throw new ValidationException("The file " + backup.getFileName() + " does not exist.");
        if (sameFile(backup, dao.getFile())) throw new ValidationException("This is the database itself, not a backup.");
        dao.restoreFrom(backup);
    }

    private static boolean sameFile(Path a, Path b) {
        return a.toAbsolutePath().normalize().equals(b.toAbsolutePath().normalize());
    }

    // ------------------------------------------------------------------ encryption

    /** The same trees with their locations decrypted. */
    private List<Tree> open(List<Tree> stored) {
        List<Tree> list = new ArrayList<>();
        for (Tree t : stored) {
            list.add(new Tree(t.getId(), t.getSpecies(), cipher.decrypt(t.getLocation(), LOCATION_COLUMN),
                    t.getPlantedOn(), t.getMemberId(), t.getMemberName()));
        }
        return list;
    }

    /**
     * Encrypts emails and locations that are still plain text, for example rows added with sample-data.sql.
     * Called after every login; returns how many values were encrypted.
     */
    public int encryptPlainValues() {
        int count = 0;
        for (var e : dao.storedEmails().entrySet()) {
            if (!FieldCipher.isEncrypted(e.getValue())) {
                dao.setStoredEmail(e.getKey(), cipher.encrypt(e.getValue(), EMAIL_COLUMN));
                count++;
            }
        }
        for (var e : dao.storedLocations().entrySet()) {
            if (!FieldCipher.isEncrypted(e.getValue())) {
                dao.setStoredLocation(e.getKey(), cipher.encrypt(e.getValue(), LOCATION_COLUMN));
                count++;
            }
        }
        return count;
    }

    // ------------------------------------------------------------------ checks

    static String email(String email) {
        String e = required(email, "Email", MAX_EMAIL).toLowerCase();
        if (!e.matches(EMAIL)) throw new ValidationException("Email must look like name@example.com.");
        return e;
    }

    /** Not empty after removing spaces, and not longer than max. */
    static String required(String value, String field, int max) {
        String v = value == null ? "" : value.strip();
        if (v.isEmpty()) throw new ValidationException(field + " is required.");
        if (v.length() > max) throw new ValidationException(field + " must be at most " + max + " characters.");
        return v;
    }

    static LocalDate pastDate(LocalDate date, String field) {
        if (date == null) throw new ValidationException(field + " is required (pick it in the calendar).");
        if (date.isAfter(LocalDate.now())) throw new ValidationException(field + " can't be in the future.");
        if (date.getYear() < 1900) throw new ValidationException(field + " is too far in the past.");
        return date;
    }

    /** A number from 0.1 to 100 with at most one decimal; a comma works as a decimal point too. */
    static BigDecimal liters(String text) {
        String t = text == null ? "" : text.strip().replace(',', '.');
        if (t.isEmpty()) throw new ValidationException("Liters is required.");
        BigDecimal value;
        try {
            value = new BigDecimal(t);
        } catch (NumberFormatException e) {
            throw new ValidationException("Liters must be a number, for example 2.5.");
        }
        if (value.signum() <= 0 || value.compareTo(MAX_LITERS) > 0) {
            throw new ValidationException("Liters must be more than 0 and at most 100.");
        }
        if (value.stripTrailingZeros().scale() > 1) throw new ValidationException("Liters can have only one decimal, e.g. 2.5.");
        return value;
    }
}
