package kg.ecla.garden.community.ui;

/** What a game screen needs from the main app: who am I, who is the friend, and how to send moves. */
public interface GameContext {
    boolean connected();

    boolean hosting();

    /** 'X' for the host (moves first), 'O' for the friend. */
    char mySymbol();

    String friendName();

    /** Sends a game event to the friend (ignored when nobody is connected). */
    void send(int game, int action, long value);

    /** Adds a line to the Activity tab. */
    void log(String text);

    /** A game has just ended. winner: 'X' or 'O', or 'D' for a draw. The app saves the result. */
    void gameOver(String game, char winner);
}
