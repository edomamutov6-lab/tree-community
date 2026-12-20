package kg.ecla.garden.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

/** The model classes keep what they were given and show readable text in combo boxes. */
class ModelTest {

    @Test void memberText() {
        Member m = new Member(7, "Edo", "edo@mail.kg", LocalDate.of(2026, 9, 1));
        assertEquals(7, m.getId());
        assertEquals("Edo (edo@mail.kg)", m.toString());
        assertEquals(LocalDate.of(2026, 9, 1), m.getJoinedOn());
    }

    @Test void treeText() {
        Tree t = new Tree(3, "Apple", "School yard", LocalDate.of(2026, 9, 20), 7, "Edo");
        assertEquals("#3 Apple - School yard", t.toString());
        assertEquals(7, t.getMemberId());
        assertEquals("Edo", t.getMemberName());
    }

    @Test void wateringKeepsExactLiters() {
        Watering w = new Watering(1, 3, "#3 Apple", 7, "Edo", LocalDate.of(2026, 9, 21), new BigDecimal("2.5"));
        assertEquals(new BigDecimal("2.5"), w.getLiters());
        assertEquals("#3 Apple", w.getTreeName());
    }

    @Test void reportDaysAndAverage() {
        Report r = new Report(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 10), 4, 25, 2, 3,
                List.of(), List.of(), List.of());
        assertEquals(10, r.days());
        assertEquals(2.5, r.litersPerDay(), 1e-9);
        Report oneDay = new Report(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), 1, 3, 1, 1,
                List.of(), List.of(), List.of());
        assertEquals(1, oneDay.days());
    }
}
