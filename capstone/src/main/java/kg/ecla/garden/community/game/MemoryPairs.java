package kg.ecla.garden.community.game;

/**
 * Memory (find the pairs) with 16 cards = 8 pairs. Players take turns turning over two cards.
 * A pair is kept and the same player goes again; otherwise the turn passes and both cards
 * stay visible until the next card is turned. Most pairs wins.
 * The host plays X and goes first, the friend plays O.
 *
 * Both computers shuffle the cards with the same seed, so only the seed and the
 * card numbers travel over the network.
 */
public class MemoryPairs {

    public static final int PAIRS = 8;
    public static final int CARDS = PAIRS * 2;

    private final int[] deck = new int[CARDS];
    private final boolean[] matched = new boolean[CARDS];
    private boolean dealt;
    private char turn;
    private int first, second;
    private int xPairs, oPairs;
    private boolean lastWasPair;

    public MemoryPairs() {
        clear();
    }

    /** No cards on the table yet (waiting for a deal). */
    public void clear() {
        dealt = false;
        java.util.Arrays.fill(deck, -1);
        java.util.Arrays.fill(matched, false);
        turn = 'X';
        first = second = -1;
        xPairs = oPairs = 0;
        lastWasPair = false;
    }

    /** Shuffles a new game. The same seed always gives the same cards. */
    public void deal(long seed) {
        clear();
        for (int i = 0; i < CARDS; i++) deck[i] = i / 2;
        // Fisher-Yates with our own generator, so every computer and Java version shuffles the same way
        long state = seed;
        for (int i = CARDS - 1; i > 0; i--) {
            state = state * 6364136223846793005L + 1442695040888963407L;
            int j = (int) Math.floorMod(state >>> 33, (long) (i + 1));
            int t = deck[i];
            deck[i] = deck[j];
            deck[j] = t;
        }
        dealt = true;
    }

    public boolean isDealt() {
        return dealt;
    }

    public char getTurn() {
        return turn;
    }

    /** The picture number 0..PAIRS-1 on a card (also for face-down cards: the UI decides what to show). */
    public int card(int index) {
        return deck[index];
    }

    public boolean isMatched(int index) {
        return matched[index];
    }

    public boolean isFaceUp(int index) {
        return matched[index] || index == first || index == second;
    }

    /** True right after the second card of a turn was a match. */
    public boolean lastWasPair() {
        return lastWasPair;
    }

    /** True while two non-matching cards are shown (until the next card is turned). */
    public boolean showingMismatch() {
        return first >= 0 && second >= 0;
    }

    public int pairs(char symbol) {
        return symbol == 'X' ? xPairs : symbol == 'O' ? oPairs : 0;
    }

    /** Turns a card over. Returns false if that is not allowed right now. */
    public boolean flip(int index, char symbol) {
        if (!dealt || index < 0 || index >= CARDS || symbol != turn || result() != 0 || matched[index]) return false;
        if (showingMismatch()) {
            first = second = -1; // the previous turn's cards go face down
        }
        if (index == first) return false;
        lastWasPair = false;
        if (first < 0) {
            first = index;
            return true;
        }
        second = index;
        if (deck[first] == deck[second]) {
            matched[first] = matched[second] = true;
            if (symbol == 'X') xPairs++;
            else oPairs++;
            first = second = -1;
            lastWasPair = true;          // same player goes again
        } else {
            turn = (turn == 'X') ? 'O' : 'X';
        }
        return true;
    }

    /** 'X' or 'O' for a winner, 'D' for a draw, 0 while the game is going (or not dealt). */
    public char result() {
        if (!dealt || xPairs + oPairs < PAIRS) return 0;
        if (xPairs == oPairs) return 'D';
        return xPairs > oPairs ? 'X' : 'O';
    }
}
