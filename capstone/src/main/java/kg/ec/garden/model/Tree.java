package kg.ec.garden.model;

import java.time.LocalDate;

/** A tree in the garden (one row of the trees table). memberName is filled in for the lists. */
public class Tree {

    private final int id;
    private final String species;
    private final String location;
    private final LocalDate plantedOn;
    private final int memberId;
    private final String memberName;

    public Tree(int id, String species, String location, LocalDate plantedOn, int memberId, String memberName) {
        this.id = id;
        this.species = species;
        this.location = location;
        this.plantedOn = plantedOn;
        this.memberId = memberId;
        this.memberName = memberName;
    }

    public int getId() { return id; }
    public String getSpecies() { return species; }
    public String getLocation() { return location; }
    public LocalDate getPlantedOn() { return plantedOn; }
    public int getMemberId() { return memberId; }
    public String getMemberName() { return memberName; }

    /** Shown in combo boxes, e.g. "#3 Apple - School yard". */
    @Override public String toString() {
        return "#" + id + " " + species + " - " + location;
    }
}
