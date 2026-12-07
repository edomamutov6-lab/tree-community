package kg.ec.garden.service;

import java.io.IOException;
import java.io.Writer;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import kg.ec.garden.db.GardenDAO;
import kg.ec.garden.model.Member;
import kg.ec.garden.model.Tree;
import kg.ec.garden.model.Watering;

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

    private final GardenDAO dao;

    public GardenService(GardenDAO dao) {
        this.dao = dao;
    }

    // ------------------------------------------------------------------ members

    public Member addMember(String name, String email) {
        String n = required(name, "Name", MAX_NAME);
        String e = email(email);
        int id = dao.addMember(n, e);
        return new Member(id, n, e, LocalDate.now());
    }

    /** Saves a new name and email for an existing member. */
    public Member updateMember(Member m, String name, String email) {
        if (m == null) throw new ValidationException("Select a member in the list first.");
        String n = required(name, "Name", MAX_NAME);
        String e = email(email);
        if (!dao.updateMember(m.getId(), n, e)) throw new ValidationException("Member #" + m.getId() + " was not found. Refresh the list.");
        return new Member(m.getId(), n, e, m.getJoinedOn());
    }

    public List<Member> members() {
        return dao.getAllMembers();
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
        return dao.addTree(s, l, d, plantedBy.getId());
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
        if (!dao.updateTree(t.getId(), s, l, d, plantedBy.getId())) {
            throw new ValidationException("Tree #" + t.getId() + " was not found. Refresh the list.");
        }
    }

    public List<Tree> trees() {
        return dao.getAllTrees();
    }

    /** text may be empty (all trees); plantedBy null = anyone. */
    public List<Tree> searchTrees(String text, Member plantedBy) {
        String t = text == null ? "" : text.strip();
        if (t.length() > MAX_LOCATION) throw new ValidationException("Search text is too long.");
        return dao.searchTrees(t, plantedBy == null ? 0 : plantedBy.getId());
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
        return dao.thirstyTrees(7);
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
