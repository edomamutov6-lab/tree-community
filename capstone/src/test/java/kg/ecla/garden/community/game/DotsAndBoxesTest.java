package kg.ecla.garden.community.game;

import static kg.ecla.garden.community.game.DotsAndBoxes.horizontal;
import static kg.ecla.garden.community.game.DotsAndBoxes.vertical;
import static org.junit.jupiter.api.Assertions.*;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class DotsAndBoxesTest {

    @Test void everyLineHasItsOwnNumber() {
        Set<Integer> seen = new HashSet<>();
        for (int r = 0; r <= DotsAndBoxes.SIZE; r++)
            for (int c = 0; c < DotsAndBoxes.SIZE; c++) seen.add(horizontal(r, c));
        for (int r = 0; r < DotsAndBoxes.SIZE; r++)
            for (int c = 0; c <= DotsAndBoxes.SIZE; c++) seen.add(vertical(r, c));
        assertEquals(DotsAndBoxes.LINES, seen.size());
        assertTrue(seen.stream().allMatch(i -> i >= 0 && i < DotsAndBoxes.LINES));
    }

    @Test void turnsAlternateWhenNoBoxIsClosed() {
        DotsAndBoxes g = new DotsAndBoxes();
        assertFalse(g.play(0, 'O'));
        assertTrue(g.play(horizontal(0, 0), 'X'));
        assertEquals('O', g.getTurn());
        assertFalse(g.play(horizontal(0, 0), 'O'), "line already drawn");
        assertFalse(g.play(DotsAndBoxes.LINES, 'O'));
    }

    @Test void closingABoxScoresAndKeepsTheTurn() {
        DotsAndBoxes g = new DotsAndBoxes();
        assertTrue(g.play(horizontal(0, 0), 'X'));
        assertTrue(g.play(vertical(0, 0), 'O'));
        assertTrue(g.play(horizontal(1, 0), 'X'));
        assertTrue(g.play(vertical(0, 1), 'O'));   // closes box (0,0)
        assertEquals('O', g.boxOwner(0, 0));
        assertEquals(1, g.score('O'));
        assertEquals('O', g.getTurn(), "closing a box gives another turn");
    }

    @Test void oneLineCanCloseTwoBoxes() {
        DotsAndBoxes g = new DotsAndBoxes();
        int[] setup = {horizontal(0, 0), horizontal(0, 1), horizontal(1, 0), horizontal(1, 1),
                       vertical(0, 0), vertical(0, 2)};
        char s = 'X';
        for (int line : setup) {
            assertTrue(g.play(line, s));
            s = s == 'X' ? 'O' : 'X';
        }
        assertEquals('X', g.getTurn());
        assertTrue(g.play(vertical(0, 1), 'X'));
        assertEquals(2, g.score('X'));
        assertEquals('X', g.boxOwner(0, 0));
        assertEquals('X', g.boxOwner(0, 1));
    }

    @Test void gameEndsWhenAllBoxesAreTaken() {
        DotsAndBoxes g = new DotsAndBoxes();
        int drawn = 0;
        while (g.result() == 0) {
            for (int line = 0; line < DotsAndBoxes.LINES; line++) {
                if (!g.isDrawn(line)) {
                    assertTrue(g.play(line, g.getTurn()));
                    drawn++;
                    break;
                }
            }
        }
        assertEquals(DotsAndBoxes.LINES, drawn);
        assertEquals(DotsAndBoxes.SIZE * DotsAndBoxes.SIZE, g.score('X') + g.score('O'));
        char expected = g.score('X') == g.score('O') ? 'D' : g.score('X') > g.score('O') ? 'X' : 'O';
        assertEquals(expected, g.result());
    }

    @Test void resetClearsEverything() {
        DotsAndBoxes g = new DotsAndBoxes();
        g.play(0, 'X');
        g.reset();
        assertFalse(g.isDrawn(0));
        assertEquals('X', g.getTurn());
        assertEquals(0, g.score('X'));
    }
}
