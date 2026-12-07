package kg.ec.treecommunity.model;

import static kg.ec.treecommunity.model.ProfilesTest.assertMessage;
import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import kg.ec.treecommunity.db.Database;
import kg.ec.treecommunity.db.GameResultDao;
import kg.ec.treecommunity.db.ProfileDao;
import kg.ec.treecommunity.db.TestDb;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/** Game results in PostgreSQL: counted per game and per profile. */
class GameStatsTest {

    private Database db;
    private Profiles profiles;
    private GameStats edo;

    @BeforeEach void setUp() {
        db = TestDb.fresh();
        profiles = new Profiles(new ProfileDao(db));
        edo = new GameStats(new GameResultDao(db), profiles.create("Edo", "secret1", "#e91e63").id());
    }

    @Test void winnerSymbolBecomesWinLossOrDraw() {
        assertEquals(GameStats.Result.WIN, GameStats.fromWinner('X', 'X'));
        assertEquals(GameStats.Result.LOSS, GameStats.fromWinner('O', 'X'));
        assertEquals(GameStats.Result.DRAW, GameStats.fromWinner('D', 'O'));
    }

    @Test void resultsAreCountedPerGame() {
        edo.record("Connect Four", "Ann", GameStats.Result.WIN);
        edo.record("Connect Four", "Ann", GameStats.Result.WIN);
        edo.record("Connect Four", "Bob", GameStats.Result.LOSS);
        edo.record("Tic-tac-toe", "Ann", GameStats.Result.DRAW);

        List<GameResultDao.Score> scores = edo.scores();
        assertEquals(List.of(new GameResultDao.Score("Connect Four", 2, 1, 0),
                new GameResultDao.Score("Tic-tac-toe", 0, 0, 1)), scores);
        assertEquals(3, scores.get(0).played());
        assertEquals("Connect Four: 2 W / 1 L / 0 D\nTic-tac-toe: 0 W / 0 L / 1 D", edo.summary());
    }

    @Test void eachProfileHasItsOwnResults() {
        edo.record("Memory", "Ann", GameStats.Result.WIN);
        GameStats ann = new GameStats(new GameResultDao(db), profiles.create("Ann", "secret1", "#26a69a").id());
        assertEquals("No finished games yet.", ann.summary());
        assertMessage("Game name", () -> ann.record(" ", "Edo", GameStats.Result.WIN));
    }
}
