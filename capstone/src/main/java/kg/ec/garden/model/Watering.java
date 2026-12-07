package kg.ec.garden.model;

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

    public int getId() { return id; }
    public int getTreeId() { return treeId; }
    public String getTreeName() { return treeName; }
    public int getMemberId() { return memberId; }
    public String getMemberName() { return memberName; }
    public LocalDate getWateredOn() { return wateredOn; }
    public BigDecimal getLiters() { return liters; }
}
