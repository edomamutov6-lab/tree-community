package kg.ec.treecommunity.model;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.TimeZone;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class TreeStateTest {

    private static final long MINUTE = 60_000;
    private static final long DAY = TreeState.DAY_LENGTH_MILLIS;
    /** Noon (UTC) on some day, so a few hours either way stay on the same day. */
    private static final long NOON = 20_000 * DAY + DAY / 2;
    private static TimeZone saved;

    @BeforeAll static void utc() {
        saved = TimeZone.getDefault();
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"));
    }

    @AfterAll static void restore() {
        TimeZone.setDefault(saved);
    }

    @Test void newGardenStartsAt70() {
        TreeState t = new TreeState(NOON);
        assertEquals(70, t.getHealth(), 1e-9);
        assertEquals(70, t.getHostFlower(), 1e-9);
        assertEquals(70, t.getGuestFlower(), 1e-9);
        assertEquals(0, t.getStreak(NOON));
    }

    @Test void treeWithersTwoPerMinuteAndFlowersFaster() {
        TreeState t = new TreeState(NOON);
        t.tick(NOON + 10 * MINUTE);
        assertEquals(70 - 10 * TreeState.DECAY_PER_MINUTE, t.getHealth(), 1e-9);
        double flowerLoss = 10 * TreeState.DECAY_PER_MINUTE * TreeState.FLOWER_DECAY_FACTOR;
        assertEquals(70 - flowerLoss, t.getHostFlower(), 1e-9);
        assertEquals(70 - flowerLoss, t.getGuestFlower(), 1e-9);
    }

    @Test void healthNeverGoesBelowZeroOrAbove100() {
        TreeState t = new TreeState(NOON);
        t.tick(NOON + 1000 * MINUTE);
        assertEquals(0, t.getHealth(), 1e-9);
        assertEquals(0, t.getHostFlower(), 1e-9);
        TreeState full = new TreeState(NOON);
        for (int i = 0; i < 10; i++) full.waterTree(NOON);
        assertEquals(TreeState.MAX, full.getHealth(), 1e-9);
        full.setHealth(500);
        assertEquals(TreeState.MAX, full.getHealth(), 1e-9);
        full.setHealth(-5);
        assertEquals(0, full.getHealth(), 1e-9);
    }

    @Test void clockGoingBackwardsDoesNotHeal() {
        TreeState t = new TreeState(NOON);
        t.tick(NOON - 30 * MINUTE);
        assertEquals(70, t.getHealth(), 1e-9);
    }

    @Test void wateringAddsHealthToTheRightPlant() {
        TreeState t = new TreeState(NOON);
        t.waterTree(NOON);
        assertEquals(70 + TreeState.WATER_AMOUNT, t.getHealth(), 1e-9);
        t.waterFlower(true, NOON);
        assertEquals(70 + TreeState.FLOWER_WATER_AMOUNT, t.getHostFlower(), 1e-9);
        assertEquals(70, t.getGuestFlower(), 1e-9);
        t.waterFlower(false, NOON);
        assertEquals(70 + TreeState.FLOWER_WATER_AMOUNT, t.getGuestFlower(), 1e-9);
    }

    @Test void wateringAppliesWitheringFirst() {
        TreeState t = new TreeState(NOON);
        t.waterTree(NOON + 5 * MINUTE);
        assertEquals(70 - 5 * TreeState.DECAY_PER_MINUTE + TreeState.WATER_AMOUNT, t.getHealth(), 1e-9);
    }

    @Test void streakGrowsOncePerDay() {
        TreeState t = new TreeState(NOON);
        t.waterTree(NOON);
        assertEquals(1, t.getStreak(NOON));
        t.waterTree(NOON + MINUTE);           // same day: no change
        assertEquals(1, t.getStreak(NOON + MINUTE));
        for (int day = 1; day <= 6; day++) t.waterTree(NOON + day * DAY);
        assertEquals(7, t.getStreak(NOON + 6 * DAY));
    }

    @Test void streakStillCountsTheDayAfterButResetsAfterAMissedDay() {
        TreeState t = new TreeState(NOON);
        t.waterTree(NOON);
        t.waterTree(NOON + DAY);
        assertEquals(2, t.getStreak(NOON + 2 * DAY));  // not watered yet today, streak still alive
        assertEquals(0, t.getStreak(NOON + 3 * DAY));  // a whole day missed
        t.waterTree(NOON + 3 * DAY);
        assertEquals(1, t.getStreak(NOON + 3 * DAY));  // starts again
    }

    @Test void growthStages() {
        assertEquals("Sprout", TreeState.growthName(0));
        assertEquals("Sprout", TreeState.growthName(1));
        assertEquals("Sapling", TreeState.growthName(2));
        assertEquals("Sapling", TreeState.growthName(3));
        assertEquals("Young tree", TreeState.growthName(4));
        assertEquals("Young tree", TreeState.growthName(6));
        assertEquals("Big tree", TreeState.growthName(7));
        assertEquals("Big tree", TreeState.growthName(100));
    }

    @Test void healthNames() {
        assertEquals("Healthy", TreeState.healthName(100));
        assertEquals("Healthy", TreeState.healthName(75));
        assertEquals("Thirsty", TreeState.healthName(74.9));
        assertEquals("Thirsty", TreeState.healthName(45));
        assertEquals("Wilting", TreeState.healthName(44));
        assertEquals("Wilting", TreeState.healthName(15));
        assertEquals("Dried out", TreeState.healthName(14.9));
    }

    @Test void flowersReceivedFromHostAreClamped() {
        TreeState t = new TreeState(NOON);
        t.setFlowers(120, -3);
        assertEquals(100, t.getHostFlower(), 1e-9);
        assertEquals(0, t.getGuestFlower(), 1e-9);
    }
}
