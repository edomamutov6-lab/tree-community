package kg.ecla.garden.community.game;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class MemoryPairsTest {

    @Test void nothingHappensBeforeTheDeal() {
        MemoryPairs g = new MemoryPairs();
        assertFalse(g.isDealt());
        assertFalse(g.flip(0, 'X'));
        assertEquals(0, g.result());
    }

    @Test void sameSeedGivesSameCardsAndEveryPictureTwice() {
        MemoryPairs a = new MemoryPairs();
        MemoryPairs b = new MemoryPairs();
        a.deal(42);
        b.deal(42);
        int[] count = new int[MemoryPairs.PAIRS];
        for (int i = 0; i < MemoryPairs.CARDS; i++) {
            assertEquals(a.card(i), b.card(i));
            count[a.card(i)]++;
        }
        for (int c : count) assertEquals(2, c);
    }

    @Test void differentSeedsShuffleDifferently() {
        MemoryPairs a = new MemoryPairs();
        MemoryPairs b = new MemoryPairs();
        a.deal(1);
        b.deal(2);
        boolean different = false;
        for (int i = 0; i < MemoryPairs.CARDS; i++) different |= a.card(i) != b.card(i);
        assertTrue(different);
    }

    @Test void findingAPairScoresAndKeepsTheTurn() {
        MemoryPairs g = dealt();
        int[] pair = pairOf(g, 0);
        assertTrue(g.flip(pair[0], 'X'));
        assertTrue(g.isFaceUp(pair[0]));
        assertFalse(g.flip(pair[0], 'X'), "same card twice");
        assertTrue(g.flip(pair[1], 'X'));
        assertTrue(g.lastWasPair());
        assertTrue(g.isMatched(pair[0]) && g.isMatched(pair[1]));
        assertEquals(1, g.pairs('X'));
        assertEquals('X', g.getTurn());
        assertFalse(g.flip(pair[0], 'X'), "matched cards stay out of play");
    }

    @Test void missPassesTheTurnAndCardsHideOnNextFlip() {
        MemoryPairs g = dealt();
        int a = 0;
        int b = firstOtherPicture(g, a);
        assertTrue(g.flip(a, 'X'));
        assertTrue(g.flip(b, 'X'));
        assertTrue(g.showingMismatch());
        assertEquals('O', g.getTurn());
        assertFalse(g.flip(2, 'X'), "not X's turn any more");
        int c = firstOtherCard(a, b);
        assertTrue(g.flip(c, 'O'));
        assertFalse(g.isFaceUp(a) && c != a);
        assertFalse(g.isFaceUp(b) && c != b);
        assertTrue(g.isFaceUp(c));
    }

    @Test void wholeGameEndsWithAWinner() {
        MemoryPairs g = dealt();
        // X finds every pair in a row
        for (int p = 0; p < MemoryPairs.PAIRS; p++) {
            int[] pair = pairOf(g, p);
            assertTrue(g.flip(pair[0], 'X'));
            assertTrue(g.flip(pair[1], 'X'));
        }
        assertEquals(MemoryPairs.PAIRS, g.pairs('X'));
        assertEquals('X', g.result());
        assertFalse(g.flip(0, 'X'));
    }

    private static MemoryPairs dealt() {
        MemoryPairs g = new MemoryPairs();
        g.deal(12345);
        return g;
    }

    private static int[] pairOf(MemoryPairs g, int picture) {
        int[] found = new int[2];
        int n = 0;
        for (int i = 0; i < MemoryPairs.CARDS; i++) if (g.card(i) == picture) found[n++] = i;
        return found;
    }

    private static int firstOtherPicture(MemoryPairs g, int index) {
        for (int i = 0; i < MemoryPairs.CARDS; i++) if (g.card(i) != g.card(index)) return i;
        throw new AssertionError();
    }

    private static int firstOtherCard(int a, int b) {
        for (int i = 0; i < MemoryPairs.CARDS; i++) if (i != a && i != b) return i;
        throw new AssertionError();
    }
}
