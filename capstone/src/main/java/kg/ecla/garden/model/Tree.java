package kg.ecla.garden.model;

import java.time.LocalDate;

/** A tree in the garden (one row of the trees table). memberName is filled in for the lists. */
public class Tree {

    private final int id;
    private final String species;
    private final String location;
    private final LocalDate plantedOn;
    private final int memberId;
    private final String memberName;

    /**
     * @param id         primary key from the database
     * @param species    e.g. "Apple"
     * @param location   where it grows, e.g. "School yard"
     * @param plantedOn  planting date (not in the future)
     * @param memberId   who planted it (members.id)
     * @param memberName that member's name, read with a JOIN for the tables on screen
     */
    public Tree(int id, String species, String location, LocalDate plantedOn, int memberId, String memberName) {
        this.id = id;
        this.species = species;
        this.location = location;
        this.plantedOn = plantedOn;
        this.memberId = memberId;
        this.memberName = memberName;
    }

    /** Primary key in the trees table. */
    public int getId() { return id; }

    /** Kind of tree, e.g. "Apple". */
    public String getSpecies() { return species; }

    /** Where the tree grows. */
    public String getLocation() { return location; }

    /** Planting date. */
    public LocalDate getPlantedOn() { return plantedOn; }

    /** Id of the member who planted it. */
    public int getMemberId() { return memberId; }

    /** Name of the member who planted it. */
    public String getMemberName() { return memberName; }

    /** Shown in combo boxes, e.g. "#3 Apple - School yard". */
    @Override public String toString() {
        return "#" + id + " " + species + " - " + location;
    }
}
