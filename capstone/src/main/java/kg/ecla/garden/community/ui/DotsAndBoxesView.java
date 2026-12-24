package kg.ecla.garden.community.ui;

import javafx.scene.Cursor;
import javafx.scene.Node;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Line;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import kg.ecla.garden.community.game.DotsAndBoxes;
import kg.ecla.garden.community.LanRoom;

/** Dots and Boxes: click between two dots to draw a line; close a box to own it and go again. */
public class DotsAndBoxesView extends NetGameView {

    private static final double GAP = 70;
    private static final double MARGIN = 16;
    private static final Color FREE = Color.web("#e3e9dd");
    private static final Color DRAWN = Color.web("#0B1F17");
    private static final Color X_BOX = Color.web("#dcf5ad");
    private static final Color O_BOX = Color.web("#ffd2c2");

    private final DotsAndBoxes game = new DotsAndBoxes();
    private final Line[] lines = new Line[DotsAndBoxes.LINES];
    private final Rectangle[] boxes = new Rectangle[DotsAndBoxes.SIZE * DotsAndBoxes.SIZE];
    private final Text[] boxLabels = new Text[DotsAndBoxes.SIZE * DotsAndBoxes.SIZE];

    public DotsAndBoxesView(GameContext ctx) {
        super(ctx);
    }

    @Override public int id() { return LanRoom.GAME_DOTS; }

    @Override public String title() { return "Dots and Boxes"; }

    @Override protected String rules() {
        return "Take turns drawing a line between two dots. Close a box to own it and go again. Most boxes wins.";
    }

    @Override protected Node buildBoard() {
        int n = DotsAndBoxes.SIZE;
        double side = 2 * MARGIN + n * GAP;
        Pane pane = new Pane();
        pane.setPrefSize(side, side);
        pane.setMinSize(side, side);
        pane.setMaxSize(side, side);
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                Rectangle box = new Rectangle(x(c) + 4, y(r) + 4, GAP - 8, GAP - 8);
                box.setArcWidth(10);
                box.setArcHeight(10);
                box.setFill(Color.TRANSPARENT);
                Text label = new Text(x(c) + GAP / 2 - 6, y(r) + GAP / 2 + 7, "");
                label.setFont(Font.font("System", FontWeight.BOLD, 20));
                label.setFill(Color.web("#12372A"));
                boxes[r * n + c] = box;
                boxLabels[r * n + c] = label;
                pane.getChildren().addAll(box, label);
            }
        }
        for (int r = 0; r <= n; r++) {
            for (int c = 0; c < n; c++) addLine(pane, DotsAndBoxes.horizontal(r, c), x(c), y(r), x(c + 1), y(r));
        }
        for (int r = 0; r < n; r++) {
            for (int c = 0; c <= n; c++) addLine(pane, DotsAndBoxes.vertical(r, c), x(c), y(r), x(c), y(r + 1));
        }
        for (int r = 0; r <= n; r++) {
            for (int c = 0; c <= n; c++) pane.getChildren().add(new Circle(x(c), y(r), 6, Color.web("#12372A")));
        }
        return pane;
    }

    private void addLine(Pane pane, int index, double x1, double y1, double x2, double y2) {
        Line line = new Line(x1, y1, x2, y2);
        line.setStrokeWidth(8);
        line.setCursor(Cursor.HAND);
        line.setOnMouseClicked(e -> play(index));
        line.setOnMouseEntered(e -> { if (!game.isDrawn(index)) line.setStroke(Color.web("#B8F34A")); });
        line.setOnMouseExited(e -> { if (!game.isDrawn(index)) line.setStroke(FREE); });
        lines[index] = line;
        pane.getChildren().add(line);
    }

    private static double x(int col) { return MARGIN + col * GAP; }

    private static double y(int row) { return MARGIN + row * GAP; }

    private void play(int line) {
        if (needFriend()) return;
        if (game.play(line, ctx.mySymbol())) {
            ctx.send(id(), LanRoom.GAME_MOVE, line);
            refresh();
        }
    }

    @Override public void onRemote(int action, long value) {
        if (action == LanRoom.GAME_MOVE) {
            game.play((int) value, friendSymbol());
        } else if (action == LanRoom.GAME_NEW) {
            game.reset();
            ctx.log(ctx.friendName() + " started a new game of Dots and Boxes");
        }
        refresh();
    }

    @Override protected void startOver() {
        game.reset();
    }

    @Override public void refresh() {
        if (status == null) return;
        for (int i = 0; i < DotsAndBoxes.LINES; i++) {
            lines[i].setStroke(game.isDrawn(i) ? DRAWN : FREE);
            lines[i].setCursor(game.isDrawn(i) ? Cursor.DEFAULT : Cursor.HAND);
        }
        int n = DotsAndBoxes.SIZE;
        for (int r = 0; r < n; r++) {
            for (int c = 0; c < n; c++) {
                char owner = game.boxOwner(r, c);
                boxes[r * n + c].setFill(owner == 'X' ? X_BOX : owner == 'O' ? O_BOX : Color.TRANSPARENT);
                boxLabels[r * n + c].setText(owner == ' ' ? "" : owner == ctx.mySymbol() ? "Me" : initial());
                boxLabels[r * n + c].setX(x(c) + GAP / 2 - (owner == ctx.mySymbol() ? 14 : 7));
            }
        }
        String score = "You " + game.score(ctx.mySymbol()) + " : " + game.score(friendSymbol()) + " " + ctx.friendName();
        setStatus(turnStatus(game.result(), game.getTurn(), score));
    }

    private String initial() {
        String name = ctx.friendName();
        return name == null || name.isEmpty() ? "F" : name.substring(0, 1).toUpperCase();
    }
}
