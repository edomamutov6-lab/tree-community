package kg.ecla.garden.community.game;

/** Rock-paper-scissors rules. Choices: 1 = rock, 2 = paper, 3 = scissors (same numbers as on the network). */
public final class RockPaperScissors {

    public static final int ROCK = 1, PAPER = 2, SCISSORS = 3;

    private RockPaperScissors() {
    }

    /** 1 if mine beats theirs, -1 if it loses, 0 for a draw. */
    public static int outcome(int mine, int theirs) {
        if (mine < ROCK || mine > SCISSORS || theirs < ROCK || theirs > SCISSORS)
            throw new IllegalArgumentException("Choice must be 1..3.");
        return switch ((mine - theirs + 3) % 3) {
            case 0 -> 0;
            case 1 -> 1;
            default -> -1;
        };
    }

    public static String name(int choice) {
        return switch (choice) {
            case ROCK -> "Rock";
            case PAPER -> "Paper";
            case SCISSORS -> "Scissors";
            default -> "?";
        };
    }
}
