package kg.ecla.garden.community.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import kg.ecla.garden.community.LanRoom;

/**
 * A two-player game in the Game tab that talks over the room's generic game event
 * (see {@link LanRoom#sendGame}). Each game has a rules line, a board, a status line and a "New game" button.
 */
public abstract class NetGameView {

    protected final GameContext ctx;
    protected Label status;
    /** Result shown last time; when it changes from 0 (playing) to a winner, the game has just ended. */
    private char shownResult;

    protected NetGameView(GameContext ctx) {
        this.ctx = ctx;
    }

    /** One of LanRoom.GAME_*. */
    public abstract int id();

    /** Name on the game menu button. */
    public abstract String title();

    protected abstract String rules();

    protected abstract Node buildBoard();

    /** Redraws the board and the status line from the game state. */
    public abstract void refresh();

    /** A move or new game from the friend. */
    public abstract void onRemote(int action, long value);

    /** Called when the friend joins the host's garden. */
    public void onFriendJoined() {
        startOver();
        refresh();
    }

    /** Called right after this computer enters a garden (as host or guest). */
    public void onConnected() {
        startOver();
        refresh();
    }

    /** Resets the local game state (without telling the friend). */
    protected abstract void startOver();

    /** "New game" button: start over here and tell the friend. */
    protected void newGame() {
        startOver();
        ctx.send(id(), LanRoom.GAME_NEW, 0);
        refresh();
    }

    public final Parent build() {
        Label rulesLabel = new Label(rules());
        rulesLabel.getStyleClass().add("chat-hint");
        rulesLabel.setWrapText(true);
        rulesLabel.setMinHeight(Region.USE_PREF_SIZE);
        status = new Label();
        status.getStyleClass().add("call-status");
        status.setWrapText(true);
        Button again = new Button("New game");
        again.setOnAction(e -> newGame());
        status.setMinHeight(Region.USE_PREF_SIZE);
        VBox pane = new VBox(8, rulesLabel, buildBoard(), status, again);
        pane.setAlignment(Pos.TOP_CENTER);
        refresh();
        return pane;
    }

    protected char friendSymbol() {
        return ctx.mySymbol() == 'X' ? 'O' : 'X';
    }

    /** Common status text for turn-based games. result: 'X' / 'O' winner, 'D' draw, 0 still playing. */
    protected String turnStatus(char result, char turn, String score) {
        if (result != 0 && shownResult == 0 && ctx.connected()) ctx.gameOver(title(), result); // saved once per game
        shownResult = result;
        String suffix = score == null ? "" : "   " + score;
        if (result == 'D') return "Draw!" + suffix;
        if (result == ctx.mySymbol()) return "You win!" + suffix;
        if (result != 0) return ctx.friendName() + " wins!" + suffix;
        if (!ctx.connected()) return "Waiting for a friend...";
        if (turn == ctx.mySymbol()) return "Your turn" + suffix;
        return ctx.friendName() + "'s turn" + suffix;
    }

    /** Logs a hint and returns false when there is nobody to play with. */
    protected boolean needFriend() {
        if (ctx.connected()) return false;
        ctx.log(title() + " needs a friend - wait until they join");
        return true;
    }

    protected void setStatus(String text) {
        if (status != null) status.setText(text);
    }
}
