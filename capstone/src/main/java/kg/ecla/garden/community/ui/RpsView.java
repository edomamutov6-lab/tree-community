package kg.ecla.garden.community.ui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import kg.ecla.garden.community.LanRoom;
import kg.ecla.garden.community.game.RockPaperScissors;

/** Rock, paper, scissors: both pick secretly, the result shows when both have chosen. */
public class RpsView extends NetGameView {

    private final Button[] buttons = new Button[3];
    private Label score;
    private int mine, theirs;          // 0 = not chosen yet
    private int wins, losses, draws;

    public RpsView(GameContext ctx) {
        super(ctx);
    }

    @Override public int id() { return LanRoom.GAME_RPS; }

    @Override public String title() { return "Rock Paper Scissors"; }

    @Override protected String rules() {
        return "Both pick secretly. The result shows when you have both chosen. \"New game\" starts the next round.";
    }

    @Override protected Node buildBoard() {
        HBox choices = new HBox(10);
        choices.setAlignment(Pos.CENTER);
        for (int i = 0; i < 3; i++) {
            int choice = i + 1;
            Button b = new Button(RockPaperScissors.name(choice));
            b.setPrefSize(110, 70);
            b.setOnAction(e -> pick(choice));
            buttons[i] = b;
            choices.getChildren().add(b);
        }
        score = new Label();
        VBox box = new VBox(10, choices, score);
        box.setAlignment(Pos.CENTER);
        return box;
    }

    private void pick(int choice) {
        if (needFriend() || mine != 0) return;
        mine = choice;
        ctx.send(id(), LanRoom.GAME_MOVE, choice);
        if (theirs != 0) count();
        refresh();
    }

    @Override public void onRemote(int action, long value) {
        if (action == LanRoom.GAME_MOVE && theirs == 0 && value >= 1 && value <= 3) {
            theirs = (int) value;
            if (mine != 0) count();
        } else if (action == LanRoom.GAME_NEW) {
            startOver();
        }
        refresh();
    }

    private void count() {
        int r = RockPaperScissors.outcome(mine, theirs);
        if (r == 0) draws++;
        else if (r > 0) wins++;
        else losses++;
    }

    @Override protected void startOver() {
        mine = 0;
        theirs = 0;
    }

    @Override public void refresh() {
        if (status == null) return;
        boolean done = mine != 0 && theirs != 0;
        for (int i = 0; i < 3; i++) buttons[i].setDisable(!ctx.connected() || mine != 0);
        score.setText("You " + wins + " : " + losses + " " + (ctx.friendName() == null ? "friend" : ctx.friendName())
                + (draws > 0 ? "   (draws " + draws + ")" : ""));
        if (!ctx.connected()) setStatus("Waiting for a friend...");
        else if (done) {
            int r = RockPaperScissors.outcome(mine, theirs);
            setStatus("You: " + RockPaperScissors.name(mine) + "   vs   " + ctx.friendName() + ": "
                    + RockPaperScissors.name(theirs) + "\n" + (r == 0 ? "Draw!" : r > 0 ? "You win!" : ctx.friendName() + " wins!"));
        } else if (mine != 0) setStatus("You chose " + RockPaperScissors.name(mine) + ". Waiting for " + ctx.friendName() + "...");
        else if (theirs != 0) setStatus(ctx.friendName() + " has chosen. Your move!");
        else setStatus("Choose rock, paper or scissors");
    }
}
