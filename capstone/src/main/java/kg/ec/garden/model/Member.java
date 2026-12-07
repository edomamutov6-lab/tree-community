package kg.ec.garden.model;

import java.time.LocalDate;

/** A person who looks after the trees (one row of the members table). */
public class Member {

    private final int id;
    private final String name;
    private final String email;
    private final LocalDate joinedOn;

    public Member(int id, String name, String email, LocalDate joinedOn) {
        this.id = id;
        this.name = name;
        this.email = email;
        this.joinedOn = joinedOn;
    }

    public int getId() { return id; }
    public String getName() { return name; }
    public String getEmail() { return email; }
    public LocalDate getJoinedOn() { return joinedOn; }

    /** Shown in combo boxes, e.g. "Edo (edo@mail.kg)". */
    @Override public String toString() {
        return name + " (" + email + ")";
    }
}
