package kg.ec.treecommunity;

import java.io.IOException;
import java.net.*;
import java.net.URL;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;
import java.util.stream.Collectors;
import javafx.animation.AnimationTimer;
import javafx.animation.KeyFrame;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Rectangle2D;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.scene.canvas.Canvas;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;
import javafx.scene.text.FontWeight;
import javafx.scene.text.TextAlignment;
import javafx.stage.Screen;
import javafx.stage.Stage;
import javafx.util.Duration;
import kg.ec.treecommunity.db.ChatDao;
import kg.ec.treecommunity.db.ContactDao;
import kg.ec.treecommunity.db.DataAccessException;
import kg.ec.treecommunity.db.Database;
import kg.ec.treecommunity.db.DbConfig;
import kg.ec.treecommunity.db.GameResultDao;
import kg.ec.treecommunity.db.GardenDao;
import kg.ec.treecommunity.db.ProfileDao;
import kg.ec.treecommunity.game.RockPaperScissors;
import kg.ec.treecommunity.game.TicTacToe;
import kg.ec.treecommunity.ui.ConnectFourView;
import kg.ec.treecommunity.ui.DatabaseSetupView;
import kg.ec.treecommunity.ui.DotsAndBoxesView;
import kg.ec.treecommunity.ui.GameContext;
import kg.ec.treecommunity.ui.MemoryView;
import kg.ec.treecommunity.ui.NetGameView;
import kg.ec.treecommunity.lan.LanRoom;
import kg.ec.treecommunity.model.ChatHistory;
import kg.ec.treecommunity.model.ConnectionInput;
import kg.ec.treecommunity.model.DemoMode;
import kg.ec.treecommunity.model.Contacts;
import kg.ec.treecommunity.model.GameStats;
import kg.ec.treecommunity.model.LegacyImport;
import kg.ec.treecommunity.model.Profiles;
import kg.ec.treecommunity.model.TreeState;
import kg.ec.treecommunity.voice.VoiceCall;

/**
 * Tree Community: two friends on the same Wi-Fi.
 * Everyone has their own flower (water it anytime - it also tells the friend "let's talk"),
 * and the shared tree can only be watered together during a call.
 * They can also chat and play games.
 * Left side: the tree. Right side: tabs for Chat, Call, Game and Activity.
 * The host owns the tree (health, streak, saving); the guest receives updates.
 */
public final class TreeApp extends Application {

    private static final String TITLE = "Tree Community";
    /** You can water your own flower once per this many seconds. */
    private static final int FLOWER_COOLDOWN_SECONDS = 30;
    /** During a call, each person can water the tree once per this many seconds. */
    private static final int TREE_COOLDOWN_SECONDS = 10;
    /** A call that nobody answers stops ringing after this many seconds. */
    private static final int RING_TIMEOUT_SECONDS = 30;
    /** Distance of each flower from the side of the garden picture. */
    private static final double FLOWER_MARGIN = 52;

    private enum CallState { IDLE, CALLING, RINGING, IN_CALL }

    private interface RoomAction {
        void run(LanRoom room) throws IOException;
    }

    private Stage stage;
    private LanRoom room;
    private int session;
    private String myName;
    private String friendName = "Friend";
    private boolean hosting;
    private char mySymbol;

    private final TreeState tree = new TreeState();
    private final VoiceCall voice = new VoiceCall();
    private final TicTacToe game = new TicTacToe();

    /** Games that live in their own classes (ui package) and use the room's generic game event. */
    private final GameContext gameContext = new GameContext() {
        public boolean connected() { return isConnected(); }
        public boolean hosting() { return hosting; }
        public char mySymbol() { return mySymbol; }
        public String friendName() { return friendName; }
        public void send(int id, int action, long value) { sendToFriend(r -> r.sendGame(id, action, value)); }
        public void log(String text) { addLog(text); }
        public void gameOver(String title, char winner) { recordGame(title, GameStats.fromWinner(winner, mySymbol)); }
    };
    private final List<NetGameView> moreGames = List.of(
            new ConnectFourView(gameContext), new DotsAndBoxesView(gameContext), new MemoryView(gameContext));

    private Timeline timer;
    private AnimationTimer animation;
    private Timeline titleBlink;
    private int ticks;
    private long lastFlowerMillis;
    private long lastTreeMillis;

    // call state
    private CallState callState = CallState.IDLE;
    private long callStartMillis;
    private Timeline ringLoop;
    private PauseTransition ringTimeout;
    private ScaleTransition avatarPulse;

    // water animation: falling drops and a floating "+15"
    private final List<double[]> drops = new ArrayList<>(); // {x, y, speed}
    private final Random dropRandom = new Random();
    private double plusTextY = -1;
    private double plusTextX = 0;
    private String plusText = "";
    private double plusTextAlpha = 0;

    // signed-in profile and recent friends
    private static final String NO_FRIEND_COLOR = "#b0bec5";
    // data layer (PostgreSQL); created after the database connection works
    private Database database;
    private ContactDao contactDao;
    private GardenDao gardenDao;
    private ChatDao chatDao;
    private ChatHistory chat;
    private GameResultDao gameResultDao;
    private GameStats stats;
    private Profiles profiles;
    private Profiles.Profile me;
    private Contacts contacts;
    private String friendColor = NO_FRIEND_COLOR;

    // start screen fields (kept between screens)
    private final TextField addressField = new TextField("127.0.0.1");
    private final TextField portField = new TextField("4545");
    private final TextField codeField = new TextField();

    // garden screen: tree
    private Canvas canvas;
    private ProgressBar healthBar;
    private Label healthLabel;
    private Label growthLabel;
    private Label flowersLabel;
    private Label connectionLabel;
    private Label banner;
    private PauseTransition bannerHide;
    private Button waterButton;   // the shared tree (only during a call)
    private Button flowerButton;  // your own flower (anytime)

    // garden screen: tabs
    private TabPane tabs;
    private Tab chatTab;
    private Tab callTab;
    private int unreadChat;

    // chat tab
    private VBox chatBox;
    private ScrollPane chatScroll;
    private Label chatHint;
    private TextField messageField;
    private Button sendButton;
    private Label chatError;

    // call tab
    private Label avatar;
    private Label callName;
    private Label callStatus;
    private Label callNote;
    private Button callPrimary;   // Call / Accept
    private Button callSecondary; // Cancel / Decline / Hang up
    private Button muteButton;

    // game tab
    private final Button[] cells = new Button[9];
    private Label gameStatus;
    private int myRps, friendRps;          // 0 = not chosen yet
    private boolean rpsDone;
    private int rpsWins, rpsLosses, rpsDraws;
    private Label rpsStatus;
    private Label rpsScore;
    private final Button[] rpsButtons = new Button[3];
    private Button rpsAgain;
    private char tttShownResult;      // to save each tic-tac-toe result once
    private Label statsLabel;         // "My results" from the database

    // activity tab
    private ListView<String> log;

    /** Set by "--demo=host" / "--demo=guest": sign in and connect automatically (see demo.ps1). */
    private DemoMode demo;
    private Timeline demoRetry;

    @Override public void start(Stage stage) {
        this.stage = stage;
        demo = DemoMode.fromArgs(getParameters().getRaw());
        stage.setTitle(windowTitle());
        stage.focusedProperty().addListener((obs, was, focused) -> {
            if (focused) stopTitleBlink();
        });
        // A database error that nobody caught (e.g. PostgreSQL stopped while the app runs):
        // show it to the user instead of failing silently.
        Thread.currentThread().setUncaughtExceptionHandler((thread, error) -> {
            Throwable cause = error;
            while (cause != null && !(cause instanceof DataAccessException)) cause = cause.getCause();
            if (cause != null) showError(cause.getMessage());
            else error.printStackTrace();
        });
        stage.show();
        openDatabase(DbConfig.load(), false);
    }

    // ---------------------------------------------------------------- database

    /**
     * Connects to PostgreSQL in the background, creates the tables if needed and opens the sign-in screen.
     * If it fails, the database settings screen explains why.
     *
     * @param save true when the user typed the settings: save them for the next start
     */
    private void openDatabase(DbConfig config, boolean save) {
        if (stage.getScene() == null) {
            Label wait = new Label("Connecting to the database...");
            wait.getStyleClass().add("subtitle");
            VBox box = new VBox(wait);
            box.setPadding(new Insets(40));
            stage.setScene(styledScene(box));
        }
        Thread worker = new Thread(() -> {
            try {
                Database db = new Database(config);
                db.start(); // checks the connection and creates missing tables
                ProfileDao profileDao = new ProfileDao(db);
                ContactDao contactsDao = new ContactDao(db);
                GardenDao gardensDao = new GardenDao(db);
                int imported = new LegacyImport(profileDao, contactsDao, gardensDao).run();
                if (save) config.save(DbConfig.USER_FILE);
                Platform.runLater(() -> {
                    database = db;
                    contactDao = contactsDao;
                    gardenDao = gardensDao;
                    chatDao = new ChatDao(db);
                    gameResultDao = new GameResultDao(db);
                    profiles = new Profiles(profileDao);
                    if (demo != null) { startDemo(); return; }
                    boolean none = profiles.names().isEmpty();
                    showSignIn(imported > 0 ? imported + " old profile(s) were moved into the database." : null, none);
                });
            } catch (DataAccessException | IOException e) {
                Platform.runLater(() -> showDatabaseSetup(config, e.getMessage()));
            }
        }, "tree-database");
        worker.setDaemon(true);
        worker.start();
    }

    // ---------------------------------------------------------------- demo mode

    /** Demo: sign in to the ready-made profile and put the two windows side by side. */
    private void startDemo() {
        try {
            Profiles.Profile p = demo.signIn(profiles);
            Rectangle2D screen = Screen.getPrimary().getVisualBounds();
            stage.setX(screen.getMinX() + (demo == DemoMode.HOST ? 0 : screen.getWidth() / 2));
            stage.setY(screen.getMinY());
            signedIn(p);
        } catch (IllegalArgumentException | DataAccessException e) {
            demo = null; // fall back to the normal sign-in screen
            showSignIn("Demo: " + e.getMessage(), false);
        }
    }

    /** Demo: the host opens its garden, the guest keeps trying to join until the host is ready. */
    private void autoConnect(Button host, Button join) {
        DemoMode mode = demo;
        demo = null; // only once: after "Leave" the start screen works as usual
        if (mode == DemoMode.HOST) {
            portField.setText(String.valueOf(DemoMode.PORT));
            Platform.runLater(host::fire);
            return;
        }
        try {
            codeField.setText(DemoMode.hostProfile(profiles).roomCode());
        } catch (IllegalArgumentException | DataAccessException e) {
            addLog("Demo: " + e.getMessage());
            return;
        }
        addressField.setText(DemoMode.ADDRESS);
        portField.setText(String.valueOf(DemoMode.PORT));
        if (demoRetry != null) demoRetry.stop();
        demoRetry = new Timeline(new KeyFrame(Duration.seconds(1.5), e -> {
            if (room != null) demoRetry.stop();
            else if (!join.isDisabled()) join.fire();
        }));
        demoRetry.setCycleCount(40); // about one minute
        Platform.runLater(join::fire);
        demoRetry.play();
    }

    /** Saves the hosted garden; a database problem goes to the Activity tab instead of stopping the game. */
    private void saveTree() {
        try {
            tree.save();
        } catch (DataAccessException e) {
            addLog(e.getMessage());
        }
    }

    private void showDatabaseSetup(DbConfig config, String error) {
        stage.setScene(styledScene(DatabaseSetupView.build(config, error, c -> openDatabase(c, true))));
        stage.sizeToScene();
    }

    /** A pop-up for errors that happen outside a form (the window stays usable). */
    private void showError(String message) {
        Alert alert = new Alert(Alert.AlertType.ERROR, message, ButtonType.OK);
        alert.setHeaderText("Database problem");
        alert.initOwner(stage);
        alert.show();
    }

    @Override public void stop() {
        closeRoom();
    }

    private Scene styledScene(Parent root) {
        Scene scene = new Scene(root);
        URL css = TreeApp.class.getResource("styles.css");
        if (css != null) scene.getStylesheets().add(css.toExternalForm());
        return scene;
    }

    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    /** Window title shows who is signed in - useful with two windows on one computer. */
    private String windowTitle() {
        return me == null ? TITLE : TITLE + " - " + me.name();
    }

    private static Label colorDot(String color, double size) {
        Label dot = new Label();
        dot.setMinSize(size, size);
        dot.setMaxSize(size, size);
        dot.setStyle("-fx-background-color: " + color + "; -fx-background-radius: " + size / 2 + ";");
        return dot;
    }

    /** A row of round color buttons; exactly one is always selected. */
    private static HBox colorSwatches(ToggleGroup group, String selected) {
        HBox row = new HBox(8);
        row.setAlignment(Pos.CENTER_LEFT);
        for (int i = 0; i < Profiles.COLORS.length; i++) {
            String color = Profiles.COLORS[i];
            ToggleButton b = new ToggleButton();
            b.setUserData(color);
            b.getStyleClass().add("swatch");
            b.setStyle("-fx-background-color: " + color + ";");
            b.setPrefSize(36, 36);
            b.setMinSize(36, 36);
            b.setTooltip(new Tooltip(Profiles.COLOR_NAMES[i]));
            b.setToggleGroup(group);
            if (color.equalsIgnoreCase(selected)) b.setSelected(true);
            row.getChildren().add(b);
        }
        group.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null && old != null) old.setSelected(true);
        });
        return row;
    }

    // ---------------------------------------------------------------- sign-in screen

    private void showSignIn(String message, boolean creating) {
        me = null;
        stage.setTitle(windowTitle());

        Label title = new Label("Tree Community");
        title.getStyleClass().add("title");
        Label subtitle = new Label(creating ? "Create your profile" : "Sign in to your garden");
        subtitle.getStyleClass().add("call-name");

        TextField name = new TextField();
        name.setPromptText("Your name");
        PasswordField password = new PasswordField();
        password.setPromptText("Password (at least 4 characters)");
        PasswordField repeat = new PasswordField();
        repeat.setPromptText("Repeat password");

        Label colorTitle = new Label("Your flower color");
        colorTitle.getStyleClass().add("section-title");
        ToggleGroup colors = new ToggleGroup();
        HBox swatches = colorSwatches(colors, Profiles.COLORS[0]);

        Label status = new Label(message == null ? "" : message);
        status.setWrapText(true);
        status.getStyleClass().add("form-error");

        Button primary = new Button(creating ? "Create profile" : "Sign in");
        primary.setDefaultButton(true);
        primary.setMaxWidth(Double.MAX_VALUE);
        primary.setOnAction(e -> {
            try {
                Profiles.Profile p;
                if (creating) {
                    if (!password.getText().equals(repeat.getText())) {
                        throw new IllegalArgumentException("The passwords don't match.");
                    }
                    String color = (String) colors.getSelectedToggle().getUserData();
                    p = profiles.create(name.getText(), password.getText(), color);
                } else {
                    p = profiles.signIn(name.getText(), password.getText());
                }
                signedIn(p);
            } catch (IllegalArgumentException | DataAccessException ex) {
                status.setText(ex.getMessage()); // wrong input or a database problem, said in plain words
            }
        });

        Hyperlink switchMode = new Hyperlink(creating ? "Already have a profile? Sign in" : "New here? Create a profile");
        switchMode.setOnAction(e -> showSignIn(null, !creating));

        List<String> existing = profiles.names();
        Label known = new Label(existing.isEmpty() ? "" : "Profiles on this computer: " + String.join(", ", existing));
        known.getStyleClass().add("chat-hint");
        known.setWrapText(true);
        if (!creating && existing.size() == 1) name.setText(existing.get(0));

        VBox card = new VBox(12, title, subtitle, name, password);
        if (creating) card.getChildren().addAll(repeat, colorTitle, swatches);
        card.getChildren().addAll(primary, switchMode, status, known);
        card.getStyleClass().add("card");
        card.setPrefWidth(420);

        VBox root = new VBox(card);
        root.setPadding(new Insets(30));
        root.setAlignment(Pos.CENTER);
        stage.setScene(styledScene(root));
        stage.sizeToScene();
        Platform.runLater(() -> (name.getText().isEmpty() ? name : password).requestFocus());
    }

    private void signedIn(Profiles.Profile p) {
        me = p;
        contacts = new Contacts(contactDao, p.id());
        chat = new ChatHistory(chatDao, p.id());
        stats = new GameStats(gameResultDao, p.id());
        stage.setTitle(windowTitle());
        showStartScreen("Host your garden, or join a friend on the same Wi-Fi.");
    }

    // ---------------------------------------------------------------- start screen

    private void showStartScreen(String message) {
        Label status = new Label(message);
        status.setWrapText(true);
        status.getStyleClass().add("subtitle");

        // profile row: color dot, name, change color, sign out
        Label dot = colorDot(me.flowerColor(), 22);
        Label hello = new Label("Hi, " + me.name() + "!");
        hello.getStyleClass().add("call-name");
        Label colorInfo = new Label(Profiles.colorName(me.flowerColor()) + " flower");
        colorInfo.getStyleClass().add("chat-hint");
        ToggleGroup colors = new ToggleGroup();
        HBox swatches = colorSwatches(colors, me.flowerColor());
        show(swatches, false);
        colors.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null) return;
            try {
                me = profiles.changeColor(me, (String) now.getUserData());
                dot.setStyle("-fx-background-color: " + me.flowerColor() + "; -fx-background-radius: 11;");
                colorInfo.setText(Profiles.colorName(me.flowerColor()) + " flower");
            } catch (IllegalArgumentException | DataAccessException ex) {
                status.setText(ex.getMessage());
            }
        });
        Button changeColor = new Button("Change color");
        changeColor.getStyleClass().add("small-button");
        changeColor.setOnAction(e -> show(swatches, !swatches.isVisible()));
        Button signOut = new Button("Sign out");
        signOut.getStyleClass().add("small-button");
        signOut.setOnAction(e -> showSignIn("You signed out.", false));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox profileRow = new HBox(10, dot, new VBox(2, hello, colorInfo), spacer, changeColor, signOut);
        profileRow.setAlignment(Pos.CENTER_LEFT);

        // host
        Label hostTitle = new Label("Host my garden");
        hostTitle.getStyleClass().add("section-title");
        Label hostInfo = new Label("Friends join with your IP " + localAddresses() + ", port " + portField.getText().strip()
                + " and your room code " + me.roomCode() + ". The code stays the same, so friends can rejoin in one click.");
        hostInfo.getStyleClass().add("chat-hint");
        hostInfo.setWrapText(true);
        Button host = new Button("Host my garden");
        host.setMaxWidth(Double.MAX_VALUE);

        // join
        Label joinTitle = new Label("Join a friend");
        joinTitle.getStyleClass().add("section-title");
        codeField.setPromptText("4 digits");
        GridPane fields = new GridPane();
        fields.setHgap(8);
        fields.setVgap(8);
        fields.addRow(0, new Label("Host IP"), addressField, new Label("Port"), portField);
        fields.addRow(1, new Label("Code"), codeField);
        portField.setPrefColumnCount(5);
        Button join = new Button("Join friend's garden");
        join.setMaxWidth(Double.MAX_VALUE);

        host.setOnAction(e -> connect(true, status, host, join));
        join.setOnAction(e -> connect(false, status, host, join));
        if (demo != null) autoConnect(host, join);

        VBox left = new VBox(12, profileRow, swatches, new Separator(), hostTitle, hostInfo, host,
                new Separator(), joinTitle, fields, join, status);
        left.getStyleClass().add("card");
        left.setPrefWidth(480);

        // recent friends
        Label recentTitle = new Label("Recent friends");
        recentTitle.getStyleClass().add("section-title");
        VBox recent = new VBox(8);
        List<Contacts.Contact> friends = contacts.all();
        if (friends.isEmpty()) {
            Label empty = new Label("No friends yet.\nJoin a friend once and they will show up here, ready for one-click join.");
            empty.getStyleClass().add("chat-hint");
            empty.setWrapText(true);
            recent.getChildren().add(empty);
        }
        for (Contacts.Contact c : friends) {
            recent.getChildren().add(friendRow(c, status, host, join));
        }
        ScrollPane recentScroll = new ScrollPane(recent);
        recentScroll.setFitToWidth(true);
        recentScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        recentScroll.getStyleClass().add("chat-scroll");
        VBox right = new VBox(12, recentTitle, recentScroll);
        VBox.setVgrow(recentScroll, Priority.ALWAYS);
        right.getStyleClass().add("card");
        right.setPrefWidth(340);

        HBox root = new HBox(16, left, right);
        root.setPadding(new Insets(24));
        root.setAlignment(Pos.CENTER);
        stage.setScene(styledScene(root));
        stage.sizeToScene();
    }

    private HBox friendRow(Contacts.Contact c, Label status, Button host, Button join) {
        Label name = new Label(c.name());
        name.getStyleClass().add("friend-name");
        Label detail = new Label(c.address() + ":" + c.port() + "  ·  " + Contacts.ago(c.lastSeen()));
        detail.getStyleClass().add("chat-hint");

        Button joinFriend = new Button(c.hasCode() ? "Join" : "Fill in");
        joinFriend.getStyleClass().add("small-button");
        joinFriend.setTooltip(new Tooltip(c.hasCode()
                ? "Join " + c.name() + "'s garden now"
                : "Fill in the address - ask " + c.name() + " for their room code"));
        joinFriend.setOnAction(e -> {
            addressField.setText(c.address());
            portField.setText(String.valueOf(c.port()));
            codeField.setText(c.hasCode() ? c.code() : "");
            if (c.hasCode()) {
                connect(false, status, host, join);
            } else {
                status.setText("Ask " + c.name() + " for their room code and type it in Code.");
                codeField.requestFocus();
            }
        });
        Button remove = new Button("Remove");
        remove.getStyleClass().addAll("small-button", "remove-button");
        remove.setOnAction(e -> {
            contacts.forget(c.name());
            showStartScreen(c.name() + " was removed from recent friends.");
        });

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox row = new HBox(10, colorDot(c.color(), 16), new VBox(2, name, detail), spacer, joinFriend, remove);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("friend-row");
        return row;
    }

    private void connect(boolean asHost, Label status, Button host, Button join) {
        final Profiles.Profile profile = me;
        final ConnectionInput input;
        try {
            input = ConnectionInput.parse(addressField.getText(), portField.getText(), codeField.getText(), !asHost);
        } catch (IllegalArgumentException e) {
            status.setText(e.getMessage()); // says which field is wrong
            return;
        }
        final String target = input.host();
        final String entered = input.code();
        final int selectedPort = input.port();
        final int id = ++session;
        status.setText(asHost ? "Starting your garden..." : "Connecting to " + target + "...");
        host.setDisable(true);
        join.setDisable(true);
        Thread worker = new Thread(() -> {
            try {
                LanRoom created = asHost
                        ? LanRoom.host(profile.name(), profile.flowerColor(), selectedPort, profile.roomCode(), listener(id))
                        : LanRoom.join(target, selectedPort, profile.name(), profile.flowerColor(), entered, listener(id));
                Platform.runLater(() -> {
                    if (id != session) { created.close(); return; }
                    room = created;
                    myName = profile.name();
                    hosting = asHost;
                    mySymbol = asHost ? 'X' : 'O';
                    if (asHost) {
                        tree.useProfile(gardenDao, profile.id());
                        tree.load();
                        friendName = "Friend";
                        friendColor = NO_FRIEND_COLOR;
                    } else {
                        friendName = created.peerName() == null ? "Friend" : created.peerName();
                        friendColor = created.peerColor() == null ? NO_FRIEND_COLOR : created.peerColor();
                        contacts.remember(friendName, target, selectedPort, entered, friendColor);
                    }
                    game.reset();
                    showGarden();
                    if (!asHost) showChatHistory();
                    moreGames.forEach(NetGameView::onConnected);
                });
            } catch (IOException | IllegalArgumentException e) {
                ui(id, () -> {
                    status.setText("Connection: " + e.getMessage());
                    host.setDisable(false);
                    join.setDisable(false);
                });
            }
        }, "tree-connect");
        worker.setDaemon(true);
        worker.start();
    }

    // ---------------------------------------------------------------- garden screen

    private void showGarden() {
        connectionLabel = new Label();
        connectionLabel.getStyleClass().add("status-label");
        connectionLabel.setWrapText(true);
        Button leave = new Button("Leave");
        leave.setOnAction(e -> leaveGarden("You left the garden."));
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox topBar = new HBox(10, connectionLabel, spacer, leave);
        topBar.setAlignment(Pos.CENTER_LEFT);

        banner = new Label();
        banner.getStyleClass().add("banner");
        show(banner, false);
        bannerHide = new PauseTransition(Duration.seconds(4));
        bannerHide.setOnFinished(e -> show(banner, false));

        // left: the tree
        canvas = new Canvas(380, 420);
        healthLabel = new Label();
        healthLabel.getStyleClass().add("health-label");
        growthLabel = new Label();
        growthLabel.getStyleClass().add("growth-label");
        flowersLabel = new Label();
        flowersLabel.getStyleClass().add("growth-label");
        healthBar = new ProgressBar();
        healthBar.setPrefWidth(380);
        flowerButton = new Button("Water my flower");
        flowerButton.getStyleClass().add("flower-button");
        flowerButton.setPrefWidth(185);
        flowerButton.setOnAction(e -> waterMyFlower());
        waterButton = new Button("Water tree together");
        waterButton.getStyleClass().add("water-button");
        waterButton.setPrefWidth(185);
        waterButton.setOnAction(e -> waterTreeTogether());
        HBox waterRow = new HBox(10, flowerButton, waterButton);
        VBox left = new VBox(10, canvas, healthLabel, healthBar, growthLabel, flowersLabel, waterRow);
        left.getStyleClass().add("card");

        // right: tabs
        chatTab = new Tab("Chat", buildChatTab());
        callTab = new Tab("Call", buildCallTab());
        Tab gameTab = new Tab("Game", buildGameTab());
        Tab activityTab = new Tab("Activity", buildActivityTab());
        tabs = new TabPane(chatTab, callTab, gameTab, activityTab);
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.setPrefSize(400, 560);
        tabs.getSelectionModel().selectedItemProperty().addListener((obs, old, now) -> {
            if (now == chatTab) {
                unreadChat = 0;
                updateTabTitles();
                Platform.runLater(() -> messageField.requestFocus());
            }
        });
        VBox right = new VBox(tabs);
        right.getStyleClass().add("card");
        VBox.setVgrow(tabs, Priority.ALWAYS);

        HBox center = new HBox(16, left, right);
        HBox.setHgrow(right, Priority.ALWAYS);
        VBox top = new VBox(8, topBar, banner);
        BorderPane root = new BorderPane(center);
        root.setTop(top);
        BorderPane.setMargin(top, new Insets(0, 0, 12, 0));
        root.setPadding(new Insets(16));

        stage.setScene(styledScene(root));
        stage.sizeToScene();

        callState = CallState.IDLE;
        unreadChat = 0;
        updateConnection();
        updateCallUi();
        updateTabTitles();
        refreshGame();
        updateTreeLabels();
        addLog("Welcome to the garden, " + myName + "!");
        if (!hosting) addLog("Connected to " + friendName);

        // Once a second: wither the tree (host), update the cooldown and the call timer.
        timer = new Timeline(new KeyFrame(Duration.seconds(1), e -> {
            if (hosting) {
                tree.tick(System.currentTimeMillis());
                sendState();
                if (++ticks % 10 == 0) saveTree();
            }
            updateTreeLabels();
            updateWaterButton();
            if (callState == CallState.IN_CALL) updateCallUi();
        }));
        timer.setCycleCount(Timeline.INDEFINITE);
        timer.play();

        // About 60 times a second: draw the tree and animate the water drops.
        animation = new AnimationTimer() {
            private long last = 0;

            @Override public void handle(long now) {
                double dt = last == 0 ? 0 : (now - last) / 1e9;
                last = now;
                updateDrops(dt);
                drawGarden();
            }
        };
        animation.start();
    }

    private Parent buildChatTab() {
        chatBox = new VBox(10);
        chatBox.setPadding(new Insets(10));
        chatHint = new Label("No messages yet. Say hi!");
        chatHint.getStyleClass().add("chat-hint");
        chatBox.getChildren().add(chatHint);

        chatScroll = new ScrollPane(chatBox);
        chatScroll.setFitToWidth(true);
        chatScroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        chatScroll.getStyleClass().add("chat-scroll");
        // keep the newest message in view
        chatBox.heightProperty().addListener((obs, old, now) -> chatScroll.setVvalue(1.0));

        messageField = new TextField();
        messageField.setPromptText("Write a message and press Enter");
        sendButton = new Button("Send");
        messageField.setOnAction(e -> sendChat());
        sendButton.setOnAction(e -> sendChat());
        HBox inputRow = new HBox(8, messageField, sendButton);
        HBox.setHgrow(messageField, Priority.ALWAYS);
        // live character counter / input error under the message field
        chatError = new Label();
        chatError.getStyleClass().add("form-error");
        show(chatError, false);
        messageField.textProperty().addListener((obs, old, now) -> {
            int length = now.strip().length();
            boolean tooLong = length > ChatHistory.MAX_LENGTH;
            chatError.setText(tooLong ? "Too long: " + length + " of " + ChatHistory.MAX_LENGTH + " characters." : "");
            show(chatError, tooLong);
            sendButton.setDisable(!isConnected() || tooLong);
        });
        Hyperlink clear = new Hyperlink("Clear chat history");
        clear.getStyleClass().add("chat-hint");
        clear.setOnAction(e -> clearChatHistory());

        VBox pane = new VBox(6, chatScroll, inputRow, chatError, clear);
        pane.setPadding(new Insets(10, 2, 2, 2));
        VBox.setVgrow(chatScroll, Priority.ALWAYS);
        return pane;
    }

    private Parent buildCallTab() {
        avatar = new Label("?");
        avatar.getStyleClass().add("avatar");
        avatar.setMinSize(120, 120);
        avatar.setMaxSize(120, 120);
        avatar.setAlignment(Pos.CENTER);
        avatarPulse = new ScaleTransition(Duration.seconds(0.6), avatar);
        avatarPulse.setFromX(1);
        avatarPulse.setFromY(1);
        avatarPulse.setToX(1.08);
        avatarPulse.setToY(1.08);
        avatarPulse.setAutoReverse(true);
        avatarPulse.setCycleCount(ScaleTransition.INDEFINITE);

        callName = new Label();
        callName.getStyleClass().add("call-name");
        callStatus = new Label();
        callStatus.getStyleClass().add("call-status");

        callPrimary = new Button("Call");
        callPrimary.setPrefWidth(120);
        callPrimary.setOnAction(e -> {
            if (callState == CallState.IDLE) startCall();
            else if (callState == CallState.RINGING) acceptCall();
        });
        callSecondary = new Button("Hang up");
        callSecondary.getStyleClass().add("hangup-button");
        callSecondary.setPrefWidth(120);
        callSecondary.setOnAction(e -> {
            switch (callState) {
                case CALLING -> { sendToFriend(r -> r.sendCall(LanRoom.CALL_END)); endCall("You cancelled the call"); }
                case RINGING -> { sendToFriend(r -> r.sendCall(LanRoom.CALL_DECLINE)); endCall("You declined the call"); }
                case IN_CALL -> { sendToFriend(r -> r.sendCall(LanRoom.CALL_END)); endCall("Call ended"); }
                default -> { }
            }
        });
        muteButton = new Button("Mute");
        muteButton.getStyleClass().add("mute-button");
        muteButton.setPrefWidth(120);
        muteButton.setOnAction(e -> {
            voice.setMuted(!voice.isMuted());
            updateCallUi();
        });
        HBox buttons = new HBox(12, callPrimary, muteButton, callSecondary);
        buttons.setAlignment(Pos.CENTER);

        callNote = new Label();
        callNote.getStyleClass().add("call-note");
        callNote.setWrapText(true);
        callNote.setMaxWidth(340);

        Label tip = new Label("Tip: watering your flower is a quiet way to say \"I'd like to talk\". The tree can only be watered together during a call.");
        tip.getStyleClass().add("chat-hint");
        tip.setWrapText(true);

        VBox pane = new VBox(14, avatar, callName, callStatus, buttons, callNote, tip);
        pane.setAlignment(Pos.CENTER);
        pane.setPadding(new Insets(24, 10, 10, 10));
        return pane;
    }

    private Parent buildGameTab() {
        // menu: one button per game, the selected game is shown below
        StackPane games = new StackPane(buildTicTacToe(), buildRockPaperScissors());
        List<String> names = new ArrayList<>(List.of("Tic-tac-toe", "Rock Paper Scissors"));
        for (NetGameView g : moreGames) {
            games.getChildren().add(g.build());
            names.add(g.title());
        }
        ToggleGroup group = new ToggleGroup();
        FlowPane menu = new FlowPane(8, 8);
        menu.setAlignment(Pos.CENTER);
        for (int i = 0; i < names.size(); i++) {
            int index = i;
            ToggleButton b = new ToggleButton(names.get(i));
            b.getStyleClass().add("game-choice");
            b.setToggleGroup(group);
            b.setOnAction(e -> {
                if (!b.isSelected()) b.setSelected(true); // always keep one game selected
                for (int k = 0; k < games.getChildren().size(); k++) {
                    show(games.getChildren().get(k), k == index);
                }
            });
            menu.getChildren().add(b);
        }
        ((ToggleButton) menu.getChildren().get(0)).setSelected(true);
        for (int k = 1; k < games.getChildren().size(); k++) show(games.getChildren().get(k), false);

        Label statsTitle = new Label("My results (saved in the database)");
        statsTitle.getStyleClass().add("section-title");
        statsLabel = new Label();
        statsLabel.getStyleClass().add("chat-hint");
        statsLabel.setWrapText(true);
        updateStats();

        VBox pane = new VBox(16, menu, games, new Separator(), statsTitle, statsLabel);
        pane.setPadding(new Insets(14, 10, 10, 10));
        ScrollPane scroll = new ScrollPane(pane);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("chat-scroll");
        return scroll;
    }

    private Parent buildTicTacToe() {
        GridPane grid = new GridPane();
        grid.setHgap(8);
        grid.setVgap(8);
        grid.setAlignment(Pos.CENTER);
        for (int i = 0; i < 9; i++) {
            int index = i;
            Button b = new Button(" ");
            b.getStyleClass().add("cell");
            b.setPrefSize(80, 80);
            b.setOnAction(e -> playMove(index));
            cells[i] = b;
            grid.add(b, i % 3, i / 3);
        }
        Label rules = new Label("Host plays X and goes first, friend plays O.");
        rules.getStyleClass().add("chat-hint");
        gameStatus = new Label();
        gameStatus.getStyleClass().add("call-status");
        Button resetButton = new Button("New game");
        resetButton.setOnAction(e -> {
            game.reset();
            sendToFriend(LanRoom::sendReset);
            refreshGame();
        });
        VBox pane = new VBox(14, rules, grid, gameStatus, resetButton);
        pane.setAlignment(Pos.TOP_CENTER);
        return pane;
    }

    private Parent buildRockPaperScissors() {
        Label rules = new Label("Both pick secretly - the result shows when you both have chosen.");
        rules.getStyleClass().add("chat-hint");
        rules.setWrapText(true);
        HBox choices = new HBox(10);
        choices.setAlignment(Pos.CENTER);
        for (int i = 0; i < 3; i++) {
            int choice = i + 1;
            Button b = new Button(rpsName(choice));
            b.getStyleClass().add("rps-button");
            b.setPrefSize(100, 70);
            b.setOnAction(e -> pickRps(choice));
            rpsButtons[i] = b;
            choices.getChildren().add(b);
        }
        rpsStatus = new Label();
        rpsStatus.getStyleClass().add("call-status");
        rpsStatus.setWrapText(true);
        rpsScore = new Label();
        rpsScore.getStyleClass().add("call-name");
        rpsAgain = new Button("Next round");
        rpsAgain.setOnAction(e -> newRpsRound(true));
        VBox pane = new VBox(16, rules, choices, rpsStatus, rpsScore, rpsAgain);
        pane.setAlignment(Pos.TOP_CENTER);
        refreshRps();
        return pane;
    }

    private Parent buildActivityTab() {
        log = new ListView<>();
        VBox pane = new VBox(log);
        pane.setPadding(new Insets(10, 2, 2, 2));
        VBox.setVgrow(log, Priority.ALWAYS);
        return pane;
    }

    private void leaveGarden(String message) {
        if (callState != CallState.IDLE) sendToFriend(r -> r.sendCall(LanRoom.CALL_END));
        closeRoom();
        showStartScreen(message);
    }

    private void closeRoom() {
        ++session;
        if (timer != null) { timer.stop(); timer = null; }
        if (animation != null) { animation.stop(); animation = null; }
        stopRinging();
        stopTitleBlink();
        voice.stop();
        voice.setMuted(false);
        callState = CallState.IDLE;
        myRps = 0;
        friendRps = 0;
        rpsDone = false;
        rpsWins = rpsLosses = rpsDraws = 0;
        if (hosting) saveTree();
        if (room != null) { room.close(); room = null; }
        drops.clear();
    }

    // ---------------------------------------------------------------- networking

    private LanRoom.Listener listener(int id) {
        return new LanRoom.Listener() {
            public void onPeer(String guest) {
                ui(id, () -> {
                    friendName = guest;
                    String color = room == null ? null : room.peerColor();
                    friendColor = color == null ? NO_FRIEND_COLOR : color;
                    InetAddress address = room == null ? null : room.peerAddress();
                    // remember who visited (we don't know their own room code yet, so port 0 / no code)
                    contacts.remember(guest, address == null ? "127.0.0.1" : address.getHostAddress(), 0, "", friendColor);
                    addLog(guest + " joined the garden");
                    addSystemChat(guest + " joined the garden");
                    showChatHistory();
                    game.reset();
                    refreshGame();
                    newRpsRound(false);
                    moreGames.forEach(NetGameView::onFriendJoined);
                    sendState();
                    updateConnection();
                    updateCallUi();
                });
            }

            public void onLeft(String who) {
                ui(id, () -> {
                    if (hosting) {
                        if (callState != CallState.IDLE) endCall(null);
                        addLog(who + " left the garden");
                        addSystemChat(who + " left the garden");
                        updateConnection();
                        updateCallUi();
                    } else {
                        leaveGarden("Host disconnected. You can join again.");
                    }
                });
            }

            public void onChat(String author, String text) {
                ui(id, () -> {
                    addChatBubble(author, text, false);
                    saveChat(author, text, false);
                });
            }

            public void onWater(String author, int target) {
                ui(id, () -> {
                    if (target == LanRoom.WATER_FLOWER) {
                        if (hosting) {
                            tree.waterFlower(false); // the guest watered the guest's flower
                            sendState();
                        }
                        startFlowerAnimation(friendFlowerX());
                        friendWateredFlower(author);
                    } else {
                        if (hosting) {
                            tree.waterTree();
                            sendState();
                        }
                        startTreeAnimation();
                        addLog(author + " watered the tree");
                        Sound.splash();
                        updateTreeLabels();
                    }
                });
            }

            public void onState(double health, int streak, double hostFlower, double guestFlower) {
                ui(id, () -> {
                    if (!hosting) {
                        tree.setHealth(health);
                        tree.setStreak(streak);
                        tree.setFlowers(hostFlower, guestFlower);
                        updateTreeLabels();
                    }
                });
            }

            public void onCall(String who, int signal) {
                ui(id, () -> handleCallSignal(signal));
            }

            public void onMove(String who, int cell) {
                ui(id, () -> {
                    game.play(cell, mySymbol == 'X' ? 'O' : 'X');
                    refreshGame();
                });
            }

            public void onReset(String who) {
                ui(id, () -> {
                    game.reset();
                    addLog(who + " started a new game");
                    refreshGame();
                });
            }

            public void onRps(String who, int choice) {
                ui(id, () -> {
                    if (choice == LanRoom.RPS_NEW_ROUND) {
                        newRpsRound(false);
                    } else {
                        friendRps = choice;
                        if (myRps != 0) resolveRps();
                        else refreshRps();
                    }
                });
            }

            public void onGame(String who, int gameId, int action, long value) {
                ui(id, () -> {
                    for (NetGameView g : moreGames) {
                        if (g.id() == gameId) g.onRemote(action, value);
                    }
                });
            }

            public void onError(String text) {
                ui(id, () -> addLog("Network: " + text));
            }
        };
    }

    private boolean isConnected() {
        return room != null && room.peerName() != null;
    }

    /** Sends something to the friend if they are connected; errors go to the activity log. */
    private void sendToFriend(RoomAction action) {
        if (!isConnected()) return;
        try {
            action.run(room);
        } catch (IOException | IllegalArgumentException e) {
            addLog(e.getMessage());
        }
    }

    private void sendState() {
        if (!hosting) return;
        double health = tree.getHealth();
        int streak = tree.getStreak();
        double hostFlower = tree.getHostFlower();
        double guestFlower = tree.getGuestFlower();
        sendToFriend(r -> r.sendState(health, streak, hostFlower, guestFlower));
    }

    // ---------------------------------------------------------------- chat

    private void sendChat() {
        if (!isConnected()) return;
        String text;
        try {
            text = ChatHistory.validate(messageField.getText()); // not empty, at most 500 characters
        } catch (IllegalArgumentException e) {
            chatError.setText(e.getMessage());
            show(chatError, true);
            return;
        }
        try {
            room.sendChat(text);
            addChatBubble(myName, text, true);
            messageField.clear();
            saveChat(myName, text, true);
        } catch (IOException | IllegalArgumentException e) {
            addLog(e.getMessage());
        }
    }

    /** Saves a message in the chat history; a database problem is logged, the chat keeps working. */
    private void saveChat(String author, String text, boolean mine) {
        try {
            chat.add(friendName, author, text, mine);
        } catch (DataAccessException | IllegalArgumentException e) {
            addLog(e.getMessage());
        }
    }

    /** Shows the last saved messages with the friend who just connected. */
    private void showChatHistory() {
        List<ChatDao.Row> old;
        try {
            old = chat.recent(friendName);
        } catch (DataAccessException e) {
            addLog(e.getMessage());
            return;
        }
        if (old.isEmpty()) return;
        addSystemChat("Earlier messages with " + friendName);
        for (ChatDao.Row m : old) addChatBubble(m.author(), m.body(), m.mine(), m.sentAt(), false);
        addSystemChat("- today -");
    }

    private void clearChatHistory() {
        if (chat == null) return;
        try {
            int deleted = chat.clear(friendName);
            chatBox.getChildren().clear();
            addSystemChat(deleted + " saved message(s) with " + friendName + " deleted");
        } catch (DataAccessException e) {
            addLog(e.getMessage());
        }
    }

    private void addChatBubble(String author, String text, boolean mine) {
        addChatBubble(author, text, mine, System.currentTimeMillis(), true);
    }

    /**
     * Adds a chat bubble. live = false for old messages from the history:
     * no sound, no unread counter, and the date is shown when it was not today.
     */
    private void addChatBubble(String author, String text, boolean mine, long sentAt, boolean live) {
        removeChatHint();
        LocalDateTime when = LocalDateTime.ofInstant(Instant.ofEpochMilli(sentAt), ZoneId.systemDefault());
        String time = when.format(DateTimeFormatter.ofPattern(
                when.toLocalDate().equals(LocalDate.now()) ? "HH:mm" : "dd.MM HH:mm"));
        Label meta = new Label((mine ? "You" : author) + "  " + time);
        meta.getStyleClass().add("bubble-meta");
        Label body = new Label(text);
        body.setWrapText(true);
        body.setMaxWidth(260);
        body.setMinHeight(Region.USE_PREF_SIZE);
        body.getStyleClass().add(mine ? "bubble-me" : "bubble-friend");

        VBox bubble = new VBox(3, meta, body);
        bubble.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        HBox row = new HBox(bubble);
        row.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        chatBox.getChildren().add(row);

        if (!mine && live) {
            Sound.splash();
            if (!chatTab.isSelected()) {
                unreadChat++;
                updateTabTitles();
            }
            if (!stage.isFocused()) startTitleBlink(author + ": new message");
        }
    }

    /** Small grey line in the chat, e.g. "Friend joined the garden". */
    private void addSystemChat(String text) {
        if (chatBox == null) return;
        removeChatHint();
        Label line = new Label(text);
        line.getStyleClass().add("chat-hint");
        HBox row = new HBox(line);
        row.setAlignment(Pos.CENTER);
        chatBox.getChildren().add(row);
    }

    private void removeChatHint() {
        if (chatHint != null) {
            chatBox.getChildren().remove(chatHint);
            chatHint = null;
        }
    }

    private void updateTabTitles() {
        if (chatTab == null) return;
        chatTab.setText(unreadChat > 0 ? "Chat (" + unreadChat + ")" : "Chat");
        callTab.setText(switch (callState) {
            case RINGING -> "Call (incoming!)";
            case CALLING -> "Call (ringing...)";
            case IN_CALL -> "Call (live)";
            default -> "Call";
        });
    }

    // ---------------------------------------------------------------- calls

    /** You press "Call": the friend's app starts ringing. */
    private void startCall() {
        if (!isConnected()) return;
        sendToFriend(r -> r.sendCall(LanRoom.CALL_REQUEST));
        callState = CallState.CALLING;
        startRinging();
        addLog("You are calling " + friendName);
        updateCallUi();
    }

    private void acceptCall() {
        sendToFriend(r -> r.sendCall(LanRoom.CALL_ACCEPT));
        enterCall();
    }

    private void handleCallSignal(int signal) {
        switch (signal) {
            case LanRoom.CALL_REQUEST -> {
                if (callState == CallState.IDLE) {
                    callState = CallState.RINGING;
                    startRinging();
                    tabs.getSelectionModel().select(callTab);
                    showBanner(friendName + " is calling you!");
                    if (!stage.isFocused()) startTitleBlink(friendName + " is calling!");
                    addLog(friendName + " is calling");
                    updateCallUi();
                } else if (callState == CallState.CALLING) {
                    // both pressed "Call" at the same time: just connect
                    sendToFriend(r -> r.sendCall(LanRoom.CALL_ACCEPT));
                    enterCall();
                } else if (callState == CallState.IN_CALL) {
                    sendToFriend(r -> r.sendCall(LanRoom.CALL_DECLINE));
                }
            }
            case LanRoom.CALL_ACCEPT -> {
                if (callState == CallState.CALLING) enterCall();
            }
            case LanRoom.CALL_DECLINE -> {
                if (callState == CallState.CALLING) endCall(friendName + " declined the call");
            }
            case LanRoom.CALL_END -> {
                if (callState == CallState.RINGING) endCall("Missed call from " + friendName);
                else if (callState != CallState.IDLE) endCall(friendName + " ended the call");
            }
            default -> { }
        }
    }

    private void enterCall() {
        stopRinging();
        callState = CallState.IN_CALL;
        callStartMillis = System.currentTimeMillis();
        callNote.setText("");
        InetAddress friend = room == null ? null : room.peerAddress();
        try {
            if (friend == null) throw new IOException("friend is not connected");
            voice.setMuted(false);
            voice.start(friend);
        } catch (Exception ex) {
            callNote.setText("No sound on this computer: " + ex.getMessage()
                    + "\n(Two windows on one PC can't share the microphone - real calls need two computers.)");
        }
        addLog("Call with " + friendName + " started");
        updateCallUi();
    }

    /** Back to "not in a call". logText may be null. */
    private void endCall(String logText) {
        stopRinging();
        voice.stop();
        voice.setMuted(false);
        callState = CallState.IDLE;
        if (callNote != null) callNote.setText("");
        if (logText != null) {
            addLog(logText);
            callStatus.setText(logText);
        }
        updateCallUi();
        if (logText != null) callStatus.setText(logText);
    }

    private void startRinging() {
        stopRinging();
        Sound.ring();
        ringLoop = new Timeline(new KeyFrame(Duration.seconds(2), e -> Sound.ring()));
        ringLoop.setCycleCount(Timeline.INDEFINITE);
        ringLoop.play();
        ringTimeout = new PauseTransition(Duration.seconds(RING_TIMEOUT_SECONDS));
        ringTimeout.setOnFinished(e -> {
            if (callState == CallState.CALLING) {
                sendToFriend(r -> r.sendCall(LanRoom.CALL_END));
                endCall("No answer from " + friendName);
            } else if (callState == CallState.RINGING) {
                endCall("Missed call from " + friendName);
            }
        });
        ringTimeout.play();
        if (avatarPulse != null) avatarPulse.play();
    }

    private void stopRinging() {
        if (ringLoop != null) { ringLoop.stop(); ringLoop = null; }
        if (ringTimeout != null) { ringTimeout.stop(); ringTimeout = null; }
        if (avatarPulse != null) {
            avatarPulse.stop();
            avatar.setScaleX(1);
            avatar.setScaleY(1);
        }
    }

    private void updateCallUi() {
        if (callPrimary == null) return;
        boolean connected = isConnected();
        String initial = friendName.isEmpty() ? "?" : friendName.substring(0, 1).toUpperCase();
        avatar.setText(connected ? initial : "?");
        avatar.getStyleClass().remove("ringing");
        avatar.setStyle(callState == CallState.RINGING || !connected ? "" : "-fx-background-color: " + friendColor + ";");
        callName.setText(connected ? friendName : "Nobody here yet");
        callPrimary.getStyleClass().removeAll("call-button", "accept-button");
        muteButton.getStyleClass().remove("muted");

        switch (callState) {
            case IDLE -> {
                callStatus.setText(connected ? "Not in a call" : "Wait for your friend to join the garden");
                callPrimary.setText("Call");
                callPrimary.getStyleClass().add("call-button");
                callPrimary.setDisable(!connected);
                show(callPrimary, true);
                show(muteButton, false);
                show(callSecondary, false);
            }
            case CALLING -> {
                callStatus.setText("Calling " + friendName + "...");
                show(callPrimary, false);
                show(muteButton, false);
                callSecondary.setText("Cancel");
                show(callSecondary, true);
            }
            case RINGING -> {
                avatar.getStyleClass().add("ringing");
                callStatus.setText(friendName + " is calling you");
                callPrimary.setText("Accept");
                callPrimary.getStyleClass().add("accept-button");
                callPrimary.setDisable(false);
                show(callPrimary, true);
                show(muteButton, false);
                callSecondary.setText("Decline");
                show(callSecondary, true);
            }
            case IN_CALL -> {
                long seconds = (System.currentTimeMillis() - callStartMillis) / 1000;
                callStatus.setText(String.format("In call  %02d:%02d", seconds / 60, seconds % 60)
                        + (voice.isMuted() ? "  (you are muted)" : ""));
                show(callPrimary, false);
                muteButton.setText(voice.isMuted() ? "Unmute" : "Mute");
                if (voice.isMuted()) muteButton.getStyleClass().add("muted");
                show(muteButton, true);
                callSecondary.setText("Hang up");
                show(callSecondary, true);
            }
        }
        updateTabTitles();
        updateWaterButton();
    }

    // ---------------------------------------------------------------- watering

    /** Your own flower: works anytime, even without a call. The friend sees it as "let's talk". */
    private void waterMyFlower() {
        if (cooldownLeft(lastFlowerMillis, FLOWER_COOLDOWN_SECONDS) > 0) return;
        if (!hosting && !isConnected()) return; // the guest's flower lives on the host's computer
        lastFlowerMillis = System.currentTimeMillis();
        if (hosting) {
            tree.waterFlower(true);
            sendState();
        }
        sendToFriend(r -> r.water(LanRoom.WATER_FLOWER));
        addLog("You watered your flower");
        Sound.splash();
        startFlowerAnimation(myFlowerX());
        updateTreeLabels();
        updateWaterButton();
    }

    /** The shared tree: only during a call, so you take care of it together. */
    private void waterTreeTogether() {
        if (callState != CallState.IN_CALL || !isConnected()) return;
        if (cooldownLeft(lastTreeMillis, TREE_COOLDOWN_SECONDS) > 0) return;
        lastTreeMillis = System.currentTimeMillis();
        if (hosting) {
            tree.waterTree();
            sendState();
        }
        sendToFriend(r -> r.water(LanRoom.WATER_TREE));
        addLog("You watered the tree");
        Sound.splash();
        startTreeAnimation();
        updateTreeLabels();
        updateWaterButton();
    }

    /** The friend watered their flower: this is the "I'd like to talk" signal, so make it noticeable. */
    private void friendWateredFlower(String who) {
        String text = who + " watered their flower - maybe they want to talk!";
        addLog(text);
        Sound.chime();
        showBanner(text);
        if (!stage.isFocused()) startTitleBlink(who + " watered their flower!");
        updateTreeLabels();
    }

    private void showBanner(String text) {
        banner.setText(text);
        show(banner, true);
        bannerHide.playFromStart();
    }

    private static int cooldownLeft(long lastMillis, int cooldownSeconds) {
        long passed = (System.currentTimeMillis() - lastMillis) / 1000;
        return (int) Math.max(0, cooldownSeconds - passed);
    }

    private void updateWaterButton() {
        if (waterButton == null || flowerButton == null) return;
        boolean connected = isConnected();

        int flowerLeft = cooldownLeft(lastFlowerMillis, FLOWER_COOLDOWN_SECONDS);
        flowerButton.setDisable(flowerLeft > 0 || (!hosting && !connected));
        flowerButton.setText(flowerLeft > 0 ? "Flower again in " + flowerLeft + "s" : "Water my flower");

        boolean inCall = callState == CallState.IN_CALL && connected;
        int treeLeft = cooldownLeft(lastTreeMillis, TREE_COOLDOWN_SECONDS);
        waterButton.setDisable(!inCall || treeLeft > 0);
        if (!inCall) waterButton.setText("Tree: start a call");
        else if (treeLeft > 0) waterButton.setText("Tree again in " + treeLeft + "s");
        else waterButton.setText("Water tree together");
    }

    // ---------------------------------------------------------------- title blink

    private void startTitleBlink(String message) {
        stopTitleBlink();
        titleBlink = new Timeline(
                new KeyFrame(Duration.seconds(0), e -> stage.setTitle("* " + message + " *")),
                new KeyFrame(Duration.seconds(0.8), e -> stage.setTitle(windowTitle())),
                new KeyFrame(Duration.seconds(1.6)));
        titleBlink.setCycleCount(Timeline.INDEFINITE);
        titleBlink.play();
    }

    private void stopTitleBlink() {
        if (titleBlink != null) {
            titleBlink.stop();
            titleBlink = null;
        }
        if (stage != null) stage.setTitle(windowTitle());
    }

    // ---------------------------------------------------------------- drawing

    private void updateTreeLabels() {
        if (healthLabel == null) return;
        double h = tree.getHealth();
        int streak = tree.getStreak();
        healthBar.setProgress(h / TreeState.MAX);
        healthBar.setStyle("-fx-accent: " + toHex(healthColor(h / TreeState.MAX)) + ";");
        healthLabel.setText(String.format("%s - %.0f%%", TreeState.healthName(h), h));
        growthLabel.setText(TreeState.growthName(streak) + "   |   Streak: " + streak
                + (streak == 1 ? " day" : " days") + "  (water it together every day to grow)");
        flowersLabel.setText(String.format("Flowers:  %s %.0f%%   |   %s %.0f%%",
                hostName(), tree.getHostFlower(), guestName(), tree.getGuestFlower()));
    }

    private String hostName() {
        return hosting ? myName : friendName;
    }

    private String guestName() {
        if (hosting) return isConnected() ? friendName : "Guest";
        return myName;
    }

    private String hostColor() {
        return hosting ? me.flowerColor() : friendColor;
    }

    private String guestColor() {
        if (hosting) return isConnected() ? friendColor : NO_FRIEND_COLOR;
        return me.flowerColor();
    }

    private static Color healthColor(double t) {
        return Color.web("#e53935").interpolate(Color.web("#fbc02d"), Math.min(1, t * 2))
                .interpolate(Color.web("#43a047"), Math.max(0, t * 2 - 1));
    }

    private static String toHex(Color c) {
        return String.format("#%02x%02x%02x",
                (int) Math.round(c.getRed() * 255),
                (int) Math.round(c.getGreen() * 255),
                (int) Math.round(c.getBlue() * 255));
    }

    private double myFlowerX() {
        return hosting ? FLOWER_MARGIN : canvas.getWidth() - FLOWER_MARGIN;
    }

    private double friendFlowerX() {
        return hosting ? canvas.getWidth() - FLOWER_MARGIN : FLOWER_MARGIN;
    }

    private void startTreeAnimation() {
        if (canvas == null) return;
        startDrops(canvas.getWidth() / 2, 110, 30, "+" + (int) TreeState.WATER_AMOUNT);
    }

    private void startFlowerAnimation(double x) {
        if (canvas == null) return;
        startDrops(x, 22, 14, "+" + (int) TreeState.FLOWER_WATER_AMOUNT);
    }

    /** Rain drops falling around centerX, and a floating "+N" above it. */
    private void startDrops(double centerX, double spread, int count, String label) {
        for (int i = 0; i < count; i++) {
            double x = centerX - spread + dropRandom.nextDouble() * spread * 2;
            double y = -dropRandom.nextDouble() * 160;
            double speed = 260 + dropRandom.nextDouble() * 140;
            drops.add(new double[]{x, y, speed});
        }
        plusTextX = Math.max(30, Math.min(canvas.getWidth() - 30, centerX));
        plusTextY = 120;
        plusTextAlpha = 1;
        plusText = label;
    }

    private void updateDrops(double dt) {
        double groundY = canvas.getHeight() - 55;
        Iterator<double[]> it = drops.iterator();
        while (it.hasNext()) {
            double[] d = it.next();
            d[1] += d[2] * dt;
            if (d[1] > groundY) it.remove();
        }
        if (plusTextAlpha > 0) {
            plusTextY -= 30 * dt;
            plusTextAlpha = Math.max(0, plusTextAlpha - 0.6 * dt);
        }
    }

    private void drawGarden() {
        GraphicsContext g = canvas.getGraphicsContext2D();
        double w = canvas.getWidth();
        double H = canvas.getHeight();
        double groundY = H - 50;
        double t = tree.getHealth() / TreeState.MAX; // 0 = dried out, 1 = healthy

        // sky and ground
        g.setFill(Color.web("#efe3c8").interpolate(Color.web("#dff3ff"), t));
        g.fillRect(0, 0, w, H);
        g.setFill(Color.web("#c2a36b").interpolate(Color.web("#5fae4e"), t));
        g.fillRect(0, groundY, w, 50);

        // the tree gets bigger with the streak: Sprout -> Big tree
        int growth = TreeState.growthStage(tree.getStreak());
        double scale = new double[]{0.4, 0.6, 0.8, 1.0}[growth];
        g.save();
        g.translate(w / 2, groundY);
        g.scale(scale, scale);
        g.translate(-w / 2, -groundY);
        drawTree(g, w, H, t);
        g.restore();

        // each person's own flower: host on the left, guest on the right
        drawFlower(g, FLOWER_MARGIN, groundY, tree.getHostFlower() / 100, Color.web(hostColor()), hostName());
        drawFlower(g, w - FLOWER_MARGIN, groundY, tree.getGuestFlower() / 100, Color.web(guestColor()), guestName());

        // fallen leaves on the ground when the tree is wilting
        if (t < 0.45) {
            g.setFill(Color.web("#a0784a"));
            Random fall = new Random(7);
            int fallen = (int) ((0.45 - t) * 40);
            for (int i = 0; i < fallen; i++) {
                double x = 60 + fall.nextDouble() * (w - 120);
                double y = groundY + 5 + fall.nextDouble() * 30;
                g.fillOval(x, y, 12, 7);
            }
        }

        // water drops
        g.setFill(Color.web("#2196f3", 0.8));
        for (double[] d : drops) {
            if (d[1] < 0) continue;
            g.fillOval(d[0] - 3, d[1] - 5, 6, 10);
        }

        // floating "+15"
        if (plusTextAlpha > 0) {
            g.setFill(Color.web("#1565c0", plusTextAlpha));
            g.setFont(Font.font("System", FontWeight.BOLD, 26));
            g.setTextAlign(TextAlignment.CENTER);
            g.fillText(plusText, plusTextX, plusTextY);
        }
    }

    /** A flower that droops and turns brown when it is thirsty. f = 0 (dry) .. 1 (healthy). */
    private void drawFlower(GraphicsContext g, double x, double groundY, double f, Color petal, String owner) {
        double stemHeight = 70;
        double droop = (1 - f) * 28; // the head bends sideways when dry
        double headX = x + droop;
        double headY = groundY - stemHeight + droop * 0.8;

        Color stem = Color.web("#9e8a5a").interpolate(Color.web("#388e3c"), f);
        g.setStroke(stem);
        g.setLineWidth(4);
        g.beginPath();
        g.moveTo(x, groundY);
        g.quadraticCurveTo(x, groundY - stemHeight * 0.6, headX, headY);
        g.stroke();

        // two leaves on the stem
        g.setFill(stem);
        g.fillOval(x - 16, groundY - 30, 16, 8);
        g.fillOval(x, groundY - 42, 16, 8);

        // petals
        Color color = Color.web("#a0784a").interpolate(petal, f);
        g.setFill(color);
        int petals = 6;
        double size = 12 + 6 * f;
        for (int i = 0; i < petals; i++) {
            double a = Math.PI * 2 * i / petals;
            double px = headX + Math.cos(a) * size * 0.8;
            double py = headY + Math.sin(a) * size * 0.8;
            g.fillOval(px - size / 2, py - size / 2, size, size);
        }
        g.setFill(Color.web("#fdd835").interpolate(Color.web("#8d6e63"), 1 - f));
        g.fillOval(headX - 7, headY - 7, 14, 14);

        // owner's name on the ground
        g.setFill(Color.web("#ffffff", 0.9));
        g.setFont(Font.font("System", FontWeight.BOLD, 12));
        g.setTextAlign(TextAlignment.CENTER);
        g.fillText(owner, x, groundY + 22);
    }

    private void drawTree(GraphicsContext g, double w, double H, double t) {
        Color bark = Color.web("#6b4423");
        g.setFill(bark);
        g.fillRect(w / 2 - 14, H - 175, 28, 130);
        g.setStroke(bark);
        g.setLineWidth(8);
        g.strokeLine(w / 2, H - 140, w / 2 - 60, H - 195);
        g.strokeLine(w / 2, H - 150, w / 2 + 62, H - 205);

        // leaves: fewer and browner as the tree dries out
        Color leaf = Color.web("#a0784a").interpolate(Color.web("#2e8b3d"), t);
        Random rnd = new Random(42); // fixed seed so leaves don't jump around
        int total = 70;
        int shown = (int) Math.round(total * (0.2 + 0.8 * t));
        for (int i = 0; i < total; i++) {
            double angle = rnd.nextDouble() * Math.PI * 2;
            double r = Math.sqrt(rnd.nextDouble()) * 95;
            double x = w / 2 + Math.cos(angle) * r * 1.2;
            double y = H - 235 + Math.sin(angle) * r * 0.8;
            double size = 26 + rnd.nextDouble() * 18;
            double shade = 0.85 + rnd.nextDouble() * 0.3;
            if (i < shown) {
                g.setFill(leaf.deriveColor(0, 1, shade, 1));
                g.fillOval(x - size / 2, y - size / 2, size, size);
            }
        }
    }

    // ---------------------------------------------------------------- mini-game

    private void playMove(int index) {
        if (!isConnected()) {
            addLog("Tic-tac-toe needs a friend - wait until they join");
            return;
        }
        if (game.play(index, mySymbol)) {
            sendToFriend(r -> r.sendMove(index));
            refreshGame();
        }
    }

    private void refreshGame() {
        if (gameStatus == null) return;
        for (int i = 0; i < 9; i++) {
            cells[i].setText(String.valueOf(game.cell(i)));
        }
        char r = game.result();
        if (r != 0 && tttShownResult == 0 && isConnected()) recordGame("Tic-tac-toe", GameStats.fromWinner(r, mySymbol));
        tttShownResult = r;
        if (r == 'D') gameStatus.setText("Draw!");
        else if (r == mySymbol) gameStatus.setText("You win!");
        else if (r != 0) gameStatus.setText(friendName + " wins!");
        else if (!isConnected()) gameStatus.setText("Waiting for a friend...");
        else if (game.getTurn() == mySymbol) gameStatus.setText("Your turn (" + mySymbol + ")");
        else gameStatus.setText(friendName + "'s turn");
    }

    private static String rpsName(int choice) {
        return RockPaperScissors.name(choice);
    }

    private void pickRps(int choice) {
        if (!isConnected() || myRps != 0 || rpsDone) return;
        myRps = choice;
        sendToFriend(r -> r.sendRps(choice));
        if (friendRps != 0) resolveRps();
        else refreshRps();
    }

    private void resolveRps() {
        int result = RockPaperScissors.outcome(myRps, friendRps); // 0 = draw, 1 = I win, -1 = friend wins
        String outcome;
        if (result == 0) { rpsDraws++; outcome = "Draw!"; }
        else if (result > 0) { rpsWins++; outcome = "You win!"; }
        else { rpsLosses++; outcome = friendName + " wins!"; }
        recordGame("Rock Paper Scissors",
                result == 0 ? GameStats.Result.DRAW : result > 0 ? GameStats.Result.WIN : GameStats.Result.LOSS);
        rpsDone = true;
        rpsStatus.setText("You: " + rpsName(myRps) + "   vs   " + friendName + ": " + rpsName(friendRps) + "\n" + outcome);
        refreshRps();
    }

    /** byMe = true when I pressed "Next round" (then the friend is told too). */
    private void newRpsRound(boolean byMe) {
        myRps = 0;
        friendRps = 0;
        rpsDone = false;
        if (byMe) sendToFriend(r -> r.sendRps(LanRoom.RPS_NEW_ROUND));
        refreshRps();
    }

    private void refreshRps() {
        if (rpsStatus == null) return;
        boolean connected = isConnected();
        for (int i = 0; i < 3; i++) {
            rpsButtons[i].setDisable(!connected || myRps != 0 || rpsDone);
            rpsButtons[i].getStyleClass().remove("chosen");
            if (myRps == i + 1) rpsButtons[i].getStyleClass().add("chosen");
        }
        show(rpsAgain, rpsDone);
        rpsScore.setText("You " + rpsWins + " : " + rpsLosses + " " + friendName
                + (rpsDraws > 0 ? "   (draws " + rpsDraws + ")" : ""));
        if (rpsDone) return; // keep the result text visible
        if (!connected) rpsStatus.setText("Waiting for a friend...");
        else if (myRps == 0 && friendRps == 0) rpsStatus.setText("Choose rock, paper or scissors");
        else if (myRps != 0) rpsStatus.setText("You chose " + rpsName(myRps) + ". Waiting for " + friendName + "...");
        else rpsStatus.setText(friendName + " has chosen. Your move!");
    }

    /** Saves a finished game in the database and refreshes "My results". */
    private void recordGame(String title, GameStats.Result result) {
        try {
            stats.record(title, friendName, result);
            updateStats();
        } catch (DataAccessException | IllegalArgumentException e) {
            addLog(e.getMessage());
        }
    }

    private void updateStats() {
        if (statsLabel == null || stats == null) return;
        try {
            statsLabel.setText(stats.summary());
        } catch (DataAccessException e) {
            statsLabel.setText(e.getMessage());
        }
    }

    // ---------------------------------------------------------------- helpers

    private void updateConnection() {
        if (connectionLabel == null) return;
        boolean connected = isConnected();
        if (connected) {
            connectionLabel.setText("Connected with " + friendName);
        } else if (hosting && room != null) {
            connectionLabel.setText("Room open | Host IP: " + localAddresses() + " | Port: " + room.port()
                    + " | Code: " + room.code() + "  (waiting for a friend...)");
        } else {
            connectionLabel.setText("Disconnected");
        }
        messageField.setDisable(!connected);
        sendButton.setDisable(!connected);
        updateWaterButton();
        refreshGame();
        refreshRps();
        moreGames.forEach(NetGameView::refresh);
    }

    private void addLog(String text) {
        if (log == null) return;
        String time = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"));
        log.getItems().add(0, time + "  " + text);
    }

    private void ui(int id, Runnable action) {
        Platform.runLater(() -> { if (session == id) action.run(); });
    }

    private static String localAddresses() {
        try {
            String found = NetworkInterface.networkInterfaces()
                .filter(n -> { try { return n.isUp() && !n.isLoopback(); } catch (SocketException ex) { return false; } })
                .flatMap(NetworkInterface::inetAddresses)
                .filter(i -> i instanceof Inet4Address && !i.isLinkLocalAddress())
                .map(InetAddress::getHostAddress).distinct().collect(Collectors.joining(", "));
            return found.isEmpty() ? "127.0.0.1 (no Wi-Fi)" : found;
        } catch (SocketException e) {
            return "(check ipconfig)";
        }
    }

    public static void main(String[] args) { launch(args); }
}
