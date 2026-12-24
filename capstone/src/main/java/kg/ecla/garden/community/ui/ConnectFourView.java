package kg.ecla.garden.community.ui;

import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import kg.ecla.garden.community.game.ConnectFour;
import kg.ecla.garden.community.LanRoom;

/** Connect Four: click a column to drop a disc. Host is lime and goes first, friend is coral. */
public class ConnectFourView extends NetGameView {

    private static final Color RED = Color.web("#B8F34A");
    private static final Color YELLOW = Color.web("#ff8a65");
    private static final Color EMPTY = Color.web("#f4f7ef");

    private final ConnectFour game = new ConnectFour();
    private final Circle[] discs = new Circle[ConnectFour.COLS * ConnectFour.ROWS];

    public ConnectFourView(GameContext ctx) {
        super(ctx);
    }

    @Override public int id() { return LanRoom.GAME_CONNECT_FOUR; }

    @Override public String title() { return "Connect Four"; }

    @Override protected String rules() {
        return "Click a column to drop a disc. Four in a row wins. Host is lime and goes first, friend is coral.";
    }

    @Override protected Node buildBoard() {
        GridPane grid = new GridPane();
        grid.setHgap(4);
        grid.setVgap(4);
        grid.getStyleClass().add("c4-board");
        grid.setMaxWidth(GridPane.USE_PREF_SIZE);
        for (int r = 0; r < ConnectFour.ROWS; r++) {
            for (int c = 0; c < ConnectFour.COLS; c++) {
                int col = c;
                Circle disc = new Circle(14, EMPTY);
                StackPane slot = new StackPane(disc);
                slot.setCursor(Cursor.HAND);
                slot.setOnMouseClicked(e -> play(col));
                discs[r * ConnectFour.COLS + c] = disc;
                grid.add(slot, c, r);
            }
        }
        return grid;
    }

    private void play(int col) {
        if (needFriend()) return;
        if (game.play(col, ctx.mySymbol()) >= 0) {
            ctx.send(id(), LanRoom.GAME_MOVE, col);
            refresh();
        }
    }

    @Override public void onRemote(int action, long value) {
        if (action == LanRoom.GAME_MOVE) {
            game.play((int) value, friendSymbol());
        } else if (action == LanRoom.GAME_NEW) {
            game.reset();
            ctx.log(ctx.friendName() + " started a new game of Connect Four");
        }
        refresh();
    }

    @Override protected void startOver() {
        game.reset();
    }

    @Override public void refresh() {
        if (status == null) return;
        for (int r = 0; r < ConnectFour.ROWS; r++) {
            for (int c = 0; c < ConnectFour.COLS; c++) {
                char s = game.cell(r, c);
                discs[r * ConnectFour.COLS + c].setFill(s == 'X' ? RED : s == 'O' ? YELLOW : EMPTY);
            }
        }
        String me = ctx.mySymbol() == 'X' ? "lime" : "coral";
        setStatus(turnStatus(game.result(), game.getTurn(), null)
                + (game.result() == 0 && ctx.connected() && game.getTurn() == ctx.mySymbol() ? " (" + me + ")" : ""));
    }
}
