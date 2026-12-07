package kg.ec.treecommunity.model;

import java.util.List;
import kg.ec.treecommunity.db.GameResultDao;

/**
 * Game results of one profile (business layer): every finished game is saved,
 * the Game tab shows wins / losses / draws per game. Stored by {@link GameResultDao}.
 */
public final class GameStats {

    public enum Result {
        WIN('W'), LOSS('L'), DRAW('D');

        final char code;

        Result(char code) {
            this.code = code;
        }
    }

    private final GameResultDao dao;
    private final int profileId;

    public GameStats(GameResultDao dao, int profileId) {
        this.dao = dao;
        this.profileId = profileId;
    }

    /**
     * Result of a turn-based game from my point of view.
     *
     * @param winner 'X' / 'O' for the winner, 'D' for a draw
     * @param me     my symbol, 'X' or 'O'
     */
    public static Result fromWinner(char winner, char me) {
        if (winner == 'D') return Result.DRAW;
        return winner == me ? Result.WIN : Result.LOSS;
    }

    public void record(String game, String opponent, Result result) {
        if (game == null || game.isBlank()) throw new IllegalArgumentException("Game name is missing.");
        dao.add(profileId, game, opponent == null || opponent.isBlank() ? "Friend" : opponent, result.code);
    }

    public List<GameResultDao.Score> scores() {
        return dao.scores(profileId);
    }

    /** One line per game: "Connect Four: 3 W / 1 L / 0 D". */
    public String summary() {
        List<GameResultDao.Score> scores = scores();
        if (scores.isEmpty()) return "No finished games yet.";
        StringBuilder sb = new StringBuilder();
        for (GameResultDao.Score s : scores) {
            if (!sb.isEmpty()) sb.append('\n');
            sb.append(s.game()).append(": ").append(s.wins()).append(" W / ")
              .append(s.losses()).append(" L / ").append(s.draws()).append(" D");
        }
        return sb.toString();
    }
}
