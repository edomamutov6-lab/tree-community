package kg.ecla.garden.community.game;

import static org.junit.jupiter.api.Assertions.*;

import org.junit.jupiter.api.Test;

class ConnectFourTest {

    @Test void discsFallToTheBottom() {
        ConnectFour g = new ConnectFour();
        assertEquals(ConnectFour.ROWS - 1, g.play(3, 'X'));
        assertEquals(ConnectFour.ROWS - 2, g.play(3, 'O'));
        assertEquals('X', g.cell(ConnectFour.ROWS - 1, 3));
        assertEquals('O', g.cell(ConnectFour.ROWS - 2, 3));
    }

    @Test void wrongTurnAndBadColumnsAreRejected() {
        ConnectFour g = new ConnectFour();
        assertEquals(-1, g.play(0, 'O'));
        assertEquals(-1, g.play(-1, 'X'));
        assertEquals(-1, g.play(ConnectFour.COLS, 'X'));
    }

    @Test void fullColumnIsRejected() {
        ConnectFour g = new ConnectFour();
        char s = 'X';
        for (int i = 0; i < ConnectFour.ROWS; i++) {
            assertTrue(g.play(0, s) >= 0);
            s = s == 'X' ? 'O' : 'X';
        }
        assertFalse(g.canPlay(0));
        assertEquals(-1, g.play(0, s));
    }

    @Test void horizontalWin() {
        ConnectFour g = new ConnectFour();
        play(g, 0, 0, 1, 1, 2, 2, 3);
        assertEquals('X', g.result());
        assertEquals(-1, g.play(4, 'O'), "game is over");
    }

    @Test void verticalWinForO() {
        ConnectFour g = new ConnectFour();
        play(g, 0, 6, 1, 6, 2, 6, 0, 6);
        assertEquals('O', g.result());
    }

    @Test void diagonalWin() {
        ConnectFour g = new ConnectFour();
        // X builds a rising diagonal from column 0 to 3
        play(g, 0, 1, 1, 2, 2, 3, 2, 3, 3, 6, 3);
        assertEquals('X', g.result());
    }

    @Test void otherDiagonalWin() {
        ConnectFour g = new ConnectFour();
        // X builds a falling diagonal from column 3 to 6
        play(g, 6, 5, 5, 4, 4, 3, 4, 3, 3, 0, 3);
        assertEquals('X', g.result());
    }

    @Test void fullBoardWithoutFourIsADraw() {
        ConnectFour g = new ConnectFour();
        // columns are filled in pairs in an order that never lines up four
        int[] order = {0, 1, 0, 1, 0, 1, 1, 0, 1, 0, 1, 0,
                       2, 3, 2, 3, 2, 3, 3, 2, 3, 2, 3, 2,
                       4, 5, 4, 5, 4, 5, 5, 4, 5, 4, 5, 4,
                       6, 6, 6, 6, 6, 6};
        play(g, order);
        assertEquals('D', g.result());
    }

    @Test void resetStartsOver() {
        ConnectFour g = new ConnectFour();
        play(g, 0, 0, 1, 1, 2, 2, 3);
        g.reset();
        assertEquals(0, g.result());
        assertEquals('X', g.getTurn());
        assertEquals(' ', g.cell(ConnectFour.ROWS - 1, 0));
    }

    private static void play(ConnectFour g, int... cols) {
        char s = 'X';
        for (int c : cols) {
            assertTrue(g.play(c, s) >= 0, "column " + c);
            s = s == 'X' ? 'O' : 'X';
        }
    }
}
