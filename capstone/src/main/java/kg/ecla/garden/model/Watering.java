package kg.ecla.garden.model;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One watering of a tree by a member (one row of the waterings table). Names are filled in for the list. */
public class Watering {

    private final int id;
    private final int treeId;
    private final String treeName;
    private final int memberId;
    private final String memberName;
    private final LocalDate wateredOn;
    private final BigDecimal liters;

    /**
     * @param id         primary key from the database
     * @param treeId     watered tree (trees.id)
     * @param treeName   short tree text for the tables, e.g. "#3 Apple"
     * @param memberId   who watered (members.id)
     * @param memberName that member's name
     * @param wateredOn  date of the watering
     * @param liters     amount of water, 0.1 to 100
     */
    public Watering(int id, int treeId, String treeName, int memberId, String memberName,
                    LocalDate wateredOn, BigDecimal liters) {
        this.id = id;
        this.treeId = treeId;
        this.treeName = treeName;
        this.memberId = memberId;
        this.memberName = memberName;
        this.wateredOn = wateredOn;
        this.liters = liters;
    }

    /** Primary key in the waterings table. */
    public int getId() { return id; }

    /** Id of the watered tree. */
    public int getTreeId() { return treeId; }

    /** Short text of the tree, e.g. "#3 Apple". */
    public String getTreeName() { return treeName; }

    /** Id of the member who watered. */
    public int getMemberId() { return memberId; }

    /** Name of the member who watered. */
    public String getMemberName() { return memberName; }

    /** Date of the watering. */
    public LocalDate getWateredOn() { return wateredOn; }

    /** Liters of water (exact decimal, one digit after the point). */
    public BigDecimal getLiters() { return liters; }
}
