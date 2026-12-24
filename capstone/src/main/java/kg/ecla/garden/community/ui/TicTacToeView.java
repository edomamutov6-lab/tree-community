package kg.ecla.garden.community.ui;

import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.GridPane;
import kg.ecla.garden.community.LanRoom;
import kg.ecla.garden.community.game.TicTacToe;

/** Tic-tac-toe: the host plays X and goes first, the friend plays O. */
public class TicTacToeView extends NetGameView {

    private final TicTacToe game = new TicTacToe();
    private final Button[] cells = new Button[9];

    public TicTacToeView(GameContext ctx) {
        super(ctx);
    }

    @Override public int id() { return LanRoom.GAME_TIC_TAC_TOE; }

    @Override public String title() { return "Tic-tac-toe"; }

    @Override protected String rules() {
        return "Three in a row wins. Host plays X and goes first, friend plays O.";
    }

    @Override protected Node buildBoard() {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setMaxWidth(GridPane.USE_PREF_SIZE);
        for (int i = 0; i < 9; i++) {
            int index = i;
            Button b = new Button(" ");
            b.getStyleClass().add("ttt-cell");
            b.setPrefSize(72, 72);
            b.setOnAction(e -> play(index));
            cells[i] = b;
            grid.add(b, i % 3, i / 3);
        }
        return grid;
    }

    private void play(int cell) {
        if (needFriend()) return;
        if (game.getTurn() == ctx.mySymbol() && game.play(cell, ctx.mySymbol())) {
            ctx.send(id(), LanRoom.GAME_MOVE, cell);
            refresh();
        }
    }

    @Override public void onRemote(int action, long value) {
        if (action == LanRoom.GAME_MOVE) {
            game.play((int) value, friendSymbol());
        } else if (action == LanRoom.GAME_NEW) {
            game.reset();
            ctx.log(ctx.friendName() + " started a new game of tic-tac-toe");
        }
        refresh();
    }

    @Override protected void startOver() {
        game.reset();
    }

    @Override public void refresh() {
        if (status == null) return;
        for (int i = 0; i < 9; i++) {
            char c = game.cell(i);
            cells[i].setText(c == 0 || c == ' ' ? " " : String.valueOf(c));
            cells[i].getStyleClass().removeAll("mark-x", "mark-o");
            if (c == 'X') cells[i].getStyleClass().add("mark-x");
            if (c == 'O') cells[i].getStyleClass().add("mark-o");
        }
        setStatus(turnStatus(game.result(), game.getTurn(), null));
    }
}
