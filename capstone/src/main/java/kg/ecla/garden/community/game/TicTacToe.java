package kg.ecla.garden.community.game;

/**
 * Tic-tac-toe rules. The host plays X and moves first, the friend plays O.
 * Moves are sent over the connection as "TTT|MOVE|index".
 */
public class TicTacToe {

    private static final int[][] LINES = {
            {0, 1, 2}, {3, 4, 5}, {6, 7, 8},
            {0, 3, 6}, {1, 4, 7}, {2, 5, 8},
            {0, 4, 8}, {2, 4, 6}
    };

    private final char[] board = new char[9];
    private char turn = 'X';

    public TicTacToe() {
        reset();
    }

    public void reset() {
        for (int i = 0; i < 9; i++) board[i] = ' ';
        turn = 'X';
    }

    public char getTurn() {
        return turn;
    }

    public char cell(int i) {
        return board[i];
    }

    /** Plays a move. Returns false if it is not that player's turn, the cell is taken, or the game is over. */
    public boolean play(int index, char symbol) {
        if (index < 0 || index > 8) return false;
        if (symbol != turn || board[index] != ' ' || result() != 0) return false;
        board[index] = symbol;
        turn = (turn == 'X') ? 'O' : 'X';
        return true;
    }

    /** 'X' or 'O' for a winner, 'D' for a draw, 0 while the game is still going. */
    public char result() {
        for (int[] l : LINES) {
            char c = board[l[0]];
            if (c != ' ' && c == board[l[1]] && c == board[l[2]]) return c;
        }
        for (char c : board) if (c == ' ') return 0;
        return 'D';
    }
}
