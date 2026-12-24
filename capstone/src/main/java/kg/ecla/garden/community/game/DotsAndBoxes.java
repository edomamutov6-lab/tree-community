package kg.ecla.garden.community.game;

/**
 * Dots and Boxes on a 3 x 3 box grid (4 x 4 dots). Players take turns drawing one line.
 * Whoever closes a box owns it and draws again. Most boxes wins.
 * The host plays X and goes first, the friend plays O.
 *
 * Lines are numbered 0..23: first the 12 horizontal ones (row by row, 4 rows of 3),
 * then the 12 vertical ones (3 rows of 4).
 */
public class DotsAndBoxes {

    /** Boxes per side. */
    public static final int SIZE = 3;
    public static final int HORIZONTAL_LINES = (SIZE + 1) * SIZE;
    public static final int LINES = 2 * HORIZONTAL_LINES;

    private final boolean[] drawn = new boolean[LINES];
    private final char[] owner = new char[SIZE * SIZE];
    private char turn;
    private int xScore, oScore;

    public DotsAndBoxes() {
        reset();
    }

    public void reset() {
        java.util.Arrays.fill(drawn, false);
        java.util.Arrays.fill(owner, ' ');
        turn = 'X';
        xScore = 0;
        oScore = 0;
    }

    /** Horizontal line on dot row 0..SIZE, between dot columns col and col + 1 (col 0..SIZE-1). */
    public static int horizontal(int row, int col) {
        return row * SIZE + col;
    }

    /** Vertical line between dot rows row and row + 1 (row 0..SIZE-1), on dot column 0..SIZE. */
    public static int vertical(int row, int col) {
        return HORIZONTAL_LINES + row * (SIZE + 1) + col;
    }

    public char getTurn() {
        return turn;
    }

    public boolean isDrawn(int line) {
        return drawn[line];
    }

    /** 'X', 'O', or ' ' if the box is still open. */
    public char boxOwner(int row, int col) {
        return owner[row * SIZE + col];
    }

    public int score(char symbol) {
        return symbol == 'X' ? xScore : symbol == 'O' ? oScore : 0;
    }

    /**
     * Draws a line. Returns false if it is not that player's turn, the line is taken or the game is over.
     * If the line closes a box, the same player goes again.
     */
    public boolean play(int line, char symbol) {
        if (line < 0 || line >= LINES || drawn[line] || symbol != turn || result() != 0) return false;
        drawn[line] = true;
        int closed = 0;
        for (int r = 0; r < SIZE; r++) {
            for (int c = 0; c < SIZE; c++) {
                if (owner[r * SIZE + c] == ' ' && isClosed(r, c)) {
                    owner[r * SIZE + c] = symbol;
                    closed++;
                }
            }
        }
        if (symbol == 'X') xScore += closed;
        else oScore += closed;
        if (closed == 0) turn = (turn == 'X') ? 'O' : 'X';
        return true;
    }

    /** 'X' or 'O' for a winner, 'D' for a draw, 0 while lines are left. */
    public char result() {
        if (xScore + oScore < SIZE * SIZE) return 0;
        if (xScore == oScore) return 'D';
        return xScore > oScore ? 'X' : 'O';
    }

    private boolean isClosed(int r, int c) {
        return drawn[horizontal(r, c)] && drawn[horizontal(r + 1, c)]
                && drawn[vertical(r, c)] && drawn[vertical(r, c + 1)];
    }
}
