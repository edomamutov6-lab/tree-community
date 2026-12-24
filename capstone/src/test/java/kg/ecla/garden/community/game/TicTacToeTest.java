package kg.ecla.garden.community.game;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class TicTacToeTest {

    @Test void hostStartsAndTurnsAlternate() {
        TicTacToe g = new TicTacToe();
        assertEquals('X', g.getTurn());
        assertFalse(g.play(0, 'O'), "O cannot move first");
        assertTrue(g.play(0, 'X'));
        assertEquals('O', g.getTurn());
        assertFalse(g.play(1, 'X'), "X cannot move twice");
        assertFalse(g.play(0, 'O'), "cell already taken");
        assertFalse(g.play(9, 'O'), "outside the board");
        assertFalse(g.play(-1, 'O'), "outside the board");
    }

    @Test void rowWins() {
        TicTacToe g = new TicTacToe();
        play(g, 0, 3, 1, 4, 2);
        assertEquals('X', g.result());
        assertFalse(g.play(5, 'O'), "no moves after a win");
    }

    @Test void diagonalWinForO() {
        TicTacToe g = new TicTacToe();
        play(g, 0, 2, 1, 4, 8, 6);
        assertEquals('O', g.result());
    }

    @Test void draw() {
        TicTacToe g = new TicTacToe();
        // X O X / X O O / O X X
        play(g, 0, 1, 2, 4, 3, 5, 7, 6, 8);
        assertEquals('D', g.result());
    }

    @Test void resetClearsBoard() {
        TicTacToe g = new TicTacToe();
        play(g, 4, 0);
        g.reset();
        assertEquals('X', g.getTurn());
        for (int i = 0; i < 9; i++) assertEquals(' ', g.cell(i));
        assertEquals(0, g.result());
    }

    /** Plays cells alternately, starting with X. */
    private static void play(TicTacToe g, int... cells) {
        char s = 'X';
        for (int c : cells) {
            assertTrue(g.play(c, s), "move " + c);
            s = s == 'X' ? 'O' : 'X';
        }
    }
}
