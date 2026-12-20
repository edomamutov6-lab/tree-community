package kg.ecla.garden.model;

import java.time.LocalDate;
import java.util.List;
import kg.ecla.garden.db.GardenDAO;

/**
 * Watering report for a period of dates (both days included): totals, liters per week,
 * per member and per tree. Built by GardenService, shown on the Reports tab.
 */
public record Report(LocalDate from, LocalDate to, int waterings, double liters, int activeMembers, int wateredTrees,
                     List<GardenDAO.Count> byWeek, List<GardenDAO.Count> byMember, List<GardenDAO.Count> byTree) {

    /** Number of days in the period, e.g. 1 for a single day. */
    public long days() {
        return to.toEpochDay() - from.toEpochDay() + 1;
    }

    /** Average liters per day in the period. */
    public double litersPerDay() {
        return liters / days();
    }
}
