package kg.ecla.garden.community.game;

import static kg.ecla.garden.community.game.RockPaperScissors.*;
import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class RockPaperScissorsTest {

    @Test void winsLossesAndDraws() {
        assertEquals(1, outcome(ROCK, SCISSORS));
        assertEquals(1, outcome(PAPER, ROCK));
        assertEquals(1, outcome(SCISSORS, PAPER));
        assertEquals(-1, outcome(SCISSORS, ROCK));
        assertEquals(-1, outcome(ROCK, PAPER));
        assertEquals(-1, outcome(PAPER, SCISSORS));
        for (int c = ROCK; c <= SCISSORS; c++) assertEquals(0, outcome(c, c));
    }

    @Test void bothSidesSeeOppositeResults() {
        for (int a = ROCK; a <= SCISSORS; a++)
            for (int b = ROCK; b <= SCISSORS; b++) assertEquals(-outcome(b, a), outcome(a, b));
    }

    @Test void invalidChoiceIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> outcome(0, ROCK));
        assertThrows(IllegalArgumentException.class, () -> outcome(ROCK, 4));
    }

    @Test void names() {
        assertEquals("Rock", name(ROCK));
        assertEquals("Paper", name(PAPER));
        assertEquals("Scissors", name(SCISSORS));
        assertEquals("?", name(0));
    }
}
