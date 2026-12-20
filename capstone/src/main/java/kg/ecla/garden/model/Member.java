package kg.ecla.garden.model;

import java.time.LocalDate;

/** A person who looks after the trees (one row of the members table). */
public class Member {

    private final int id;
    private final String name;
    private final String email;
    private final LocalDate joinedOn;

    /**
     * @param id       primary key from the database (0 before saving)
     * @param name     full name, 1-50 characters
     * @param email    lower-case email, unique
     * @param joinedOn the day the member was added
     */
    public Member(int id, String name, String email, LocalDate joinedOn) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.joinedOn = joinedOn;
    }

    /** Primary key in the members table. */
    public int getId() { return id; }

    /** Name as typed in the form. */
    public String getName() { return name; }

    /** Email in lower case; no two members share one. */
    public String getEmail() { return email; }

    /** The day the member was added. */
    public LocalDate getJoinedOn() { return joinedOn; }

    /** Shown in combo boxes, e.g. "Edo (edo@mail.kg)". */
    @Override public String toString() {
        return name + " (" + email + ")";
    }
}
