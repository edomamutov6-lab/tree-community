package kg.ecla.garden.community.ui;

import java.security.SecureRandom;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.layout.GridPane;
import kg.ecla.garden.community.game.MemoryPairs;
import kg.ecla.garden.community.LanRoom;

/**
 * Memory: turn over two cards per turn and find pairs. The cards are shuffled on one computer
 * with a random seed; only the seed is sent, and the friend shuffles the same way.
 */
public class MemoryView extends NetGameView {

    /** Garden pictures. These symbols are in the standard fonts on Windows, macOS and Linux. */
    private static final String[] PICTURES = {"☀", "☂", "★", "♥", "♣", "♫", "❄", "✿"};
    private static final String[] COLORS = {"#f9a825", "#1e88e5", "#8e24aa", "#e53935", "#2e7d32", "#6d4c41", "#00acc1", "#ec407a"};

    private final MemoryPairs game = new MemoryPairs();
    private final Button[] cards = new Button[MemoryPairs.CARDS];
    private final SecureRandom random = new SecureRandom();

    public MemoryView(GameContext ctx) {
        super(ctx);
    }

    @Override public int id() { return LanRoom.GAME_MEMORY; }

    @Override public String title() { return "Memory"; }

    @Override protected String rules() {
        return "Turn over two cards. Find a pair and you go again. Most pairs wins. Host goes first.";
    }

    @Override protected Node buildBoard() {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setMaxWidth(GridPane.USE_PREF_SIZE);
        for (int i = 0; i < MemoryPairs.CARDS; i++) {
            int index = i;
            Button b = new Button();
            b.getStyleClass().add("memory-card");
            b.setPrefSize(62, 62);
            b.setOnAction(e -> flip(index));
            cards[i] = b;
            grid.add(b, i % 4, i / 4);
        }
        return grid;
    }

    private void flip(int index) {
        if (needFriend()) return;
        if (game.flip(index, ctx.mySymbol())) {
            ctx.send(id(), LanRoom.GAME_MOVE, index);
            refresh();
        }
    }

    @Override public void onRemote(int action, long value) {
        switch (action) {
            case LanRoom.GAME_MOVE -> game.flip((int) value, friendSymbol());
            case LanRoom.GAME_NEW -> {
                game.deal(value);
                ctx.log(ctx.friendName() + " dealt a new game of Memory");
            }
            case LanRoom.GAME_SYNC -> dealAndSend(); // the friend just joined and needs cards
            default -> { }
        }
        refresh();
    }

    @Override public void onFriendJoined() {
        game.clear(); // the friend asks for a deal as soon as they are in
        refresh();
    }

    @Override public void onConnected() {
        game.clear();
        if (!ctx.hosting()) ctx.send(id(), LanRoom.GAME_SYNC, 0);
        refresh();
    }

    @Override protected void startOver() {
        game.clear();
    }

    @Override protected void newGame() {
        dealAndSend();
        refresh();
    }

    private void dealAndSend() {
        long seed = random.nextLong();
        game.deal(seed);
        ctx.send(id(), LanRoom.GAME_NEW, seed);
    }

    @Override public void refresh() {
        if (status == null) return;
        for (int i = 0; i < MemoryPairs.CARDS; i++) {
            Button b = cards[i];
            b.getStyleClass().removeAll("face-up", "matched");
            if (game.isDealt() && game.isFaceUp(i)) {
                int picture = game.card(i);
                b.setText(PICTURES[picture]);
                b.setStyle("-fx-text-fill: " + COLORS[picture] + ";");
                b.getStyleClass().add(game.isMatched(i) ? "matched" : "face-up");
            } else {
                b.setText("");
                b.setStyle("");
            }
            b.setDisable(!game.isDealt());
        }
        if (!game.isDealt()) {
            setStatus(ctx.connected() ? "Dealing the cards..." : "Waiting for a friend...");
            return;
        }
        String score = "You " + game.pairs(ctx.mySymbol()) + " : " + game.pairs(friendSymbol()) + " " + ctx.friendName();
        String text = turnStatus(game.result(), game.getTurn(), score);
        if (game.result() == 0 && game.lastWasPair()) text = "Pair! " + text;
        else if (game.result() == 0 && game.showingMismatch()) text = "No pair. " + text;
        setStatus(text);
    }
}
