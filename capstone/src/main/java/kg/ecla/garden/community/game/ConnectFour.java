package kg.ecla.garden.community.game;

/**
 * Connect Four rules on a 7 x 6 board. The host plays X (red) and moves first, the friend plays O (yellow).
 * A move is just the column number 0..6; the disc falls to the lowest free row.
 */
public class ConnectFour {

    public static final int COLS = 7;
    public static final int ROWS = 6;
    private static final int[][] DIRECTIONS = {{0, 1}, {1, 0}, {1, 1}, {1, -1}};

    private final char[] board = new char[COLS * ROWS]; // row 0 is the top row
    private char turn;
    private char winner;
    private int moves;

    public ConnectFour() {
        reset();
    }

    public void reset() {
        java.util.Arrays.fill(board, ' ');
        turn = 'X';
        winner = 0;
        moves = 0;
    }

    public char getTurn() {
        return turn;
    }

    public char cell(int row, int col) {
        return board[row * COLS + col];
    }

    /** True if a disc can still be dropped into this column. */
    public boolean canPlay(int col) {
        return col >= 0 && col < COLS && board[col] == ' ' && result() == 0;
    }

    /**
     * Drops a disc. Returns the row it landed in, or -1 if it is not that player's turn,
     * the column is full or the game is over.
     */
    public int play(int col, char symbol) {
        if (symbol != turn || !canPlay(col)) return -1;
        int row = ROWS - 1;
        while (board[row * COLS + col] != ' ') row--;
        board[row * COLS + col] = symbol;
        moves++;
        if (makesFour(row, col, symbol)) winner = symbol;
        turn = (turn == 'X') ? 'O' : 'X';
        return row;
    }

    /** 'X' or 'O' for a winner, 'D' for a draw (board full), 0 while the game is still going. */
    public char result() {
        if (winner != 0) return winner;
        return moves == COLS * ROWS ? 'D' : 0;
    }

    private boolean makesFour(int row, int col, char symbol) {
        for (int[] d : DIRECTIONS) {
            int count = 1 + count(row, col, d[0], d[1], symbol) + count(row, col, -d[0], -d[1], symbol);
            if (count >= 4) return true;
        }
        return false;
    }

    private int count(int row, int col, int dr, int dc, char symbol) {
        int n = 0;
        int r = row + dr, c = col + dc;
        while (r >= 0 && r < ROWS && c >= 0 && c < COLS && board[r * COLS + c] == symbol) {
            n++;
            r += dr;
            c += dc;
        }
        return n;
    }
}
