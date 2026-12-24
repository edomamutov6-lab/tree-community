package kg.ecla.garden.controller;

import java.io.IOException;
import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import javafx.application.Platform;
import javafx.fxml.FXML;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.StackPane;
import kg.ecla.garden.community.LanRoom;
import kg.ecla.garden.community.VoiceCall;
import kg.ecla.garden.community.ui.ConnectFourView;
import kg.ecla.garden.community.ui.DotsAndBoxesView;
import kg.ecla.garden.community.ui.GameContext;
import kg.ecla.garden.community.ui.MemoryView;
import kg.ecla.garden.community.ui.NetGameView;
import kg.ecla.garden.community.ui.RpsView;
import kg.ecla.garden.community.ui.TicTacToeView;

/**
 * Friends tab: a two-person room on the local network (one opens it and gets a 4-digit code, the other joins
 * with the IP, port and code), a chat, a voice call and five games. Nothing here is saved to the database:
 * chat lines live only in this window and are gone after Log out.
 */
public class FriendsController implements LanRoom.Listener, GameContext {

    private static final String COLOR = "#2e7d32";

    private enum Call { IDLE, CALLING, RINGING, TALKING }

    @FXML private TextField portField;
    @FXML private TextField addressField;
    @FXML private TextField codeField;
    @FXML private Button hostButton;
    @FXML private Button joinButton;
    @FXML private Button leaveButton;
    @FXML private Label roomStatus;
    @FXML private ListView<String> chatList;
    @FXML private TextField messageField;
    @FXML private Button sendButton;
    @FXML private Label callStatus;
    @FXML private Button callButton;
    @FXML private Button acceptButton;
    @FXML private Button declineButton;
    @FXML private Button hangUpButton;
    @FXML private ToggleButton muteButton;
    @FXML private FlowPane gameButtons;
    @FXML private StackPane gameArea;

    private final VoiceCall voice = new VoiceCall();
    private final List<NetGameView> games = new ArrayList<>();
    private String myName;
    private volatile LanRoom room;
    private Call call = Call.IDLE;

    /** Called after login with the account name; the friend sees this name. */
    public void init(String userName) {
        myName = userName;
        games.add(new TicTacToeView(this));
        games.add(new RpsView(this));
        games.add(new ConnectFourView(this));
        games.add(new DotsAndBoxesView(this));
        games.add(new MemoryView(this));
        ToggleGroup group = new ToggleGroup();
        for (NetGameView game : games) {
            ToggleButton b = new ToggleButton(game.title());
            b.setToggleGroup(group);
            javafx.scene.Parent view = game.build();
            view.setVisible(false);
            gameArea.getChildren().add(view);
            b.setOnAction(e -> {
                gameArea.getChildren().forEach(n -> n.setVisible(false));
                view.setVisible(b.isSelected());
            });
            gameButtons.getChildren().add(b);
        }
        updateButtons();
    }

    // ------------------------------------------------------------------ room

    @FXML private void onHost() {
        int port = port();
        if (port < 0) return;
        try {
            room = LanRoom.host(myName, COLOR, port, null, this);
            Messages.ok(roomStatus, "Room is open. Tell your friend: IP " + String.join(" or ", localAddresses())
                    + ", port " + room.port() + ", code " + room.code() + ". Waiting for the friend...");
            addLine("* You opened a room, code " + room.code());
        } catch (IOException e) {
            Messages.problem(roomStatus, "Could not open a room on port " + port + ": " + e.getMessage()
                    + ". Try another port, for example 5560.");
        }
        updateButtons();
    }

    @FXML private void onJoin() {
        int port = port();
        String address = addressField.getText() == null ? "" : addressField.getText().strip();
        String code = codeField.getText() == null ? "" : codeField.getText().strip();
        if (port < 0) return;
        if (address.isEmpty()) { Messages.problem(roomStatus, "Enter your friend's IP address (127.0.0.1 if it is this computer)."); return; }
        if (!code.matches("[0-9]{4}")) { Messages.problem(roomStatus, "The room code has four digits."); return; }
        Messages.ok(roomStatus, "Connecting to " + address + ":" + port + "...");
        joinButton.setDisable(true);
        hostButton.setDisable(true);
        Thread t = new Thread(() -> {
            try {
                LanRoom joined = LanRoom.join(address, port, myName, COLOR, code, this);
                Platform.runLater(() -> {
                    room = joined;
                    Messages.ok(roomStatus, "Connected to " + joined.peerName() + ".");
                    addLine("* You joined " + joined.peerName() + "'s room");
                    games.forEach(NetGameView::onConnected);
                    updateButtons();
                });
            } catch (IOException | RuntimeException e) {
                Platform.runLater(() -> {
                    Messages.problem(roomStatus, "Could not join: " + e.getMessage());
                    updateButtons();
                });
            }
        }, "friends-join");
        t.setDaemon(true);
        t.start();
    }

    @FXML private void onLeave() {
        leave();
        Messages.ok(roomStatus, "You left the room.");
    }

    /** Leaves the room and stops a call; used by the Leave button and by Log out. */
    public void leave() {
        if (call != Call.IDLE) sendCall(LanRoom.CALL_END);
        stopVoice();
        LanRoom r = room;
        room = null;
        if (r != null) r.close();
        games.forEach(NetGameView::refresh);
        updateButtons();
    }

    /** Log out: leave the room and forget the chat. */
    public void clear() {
        leave();
        chatList.getItems().clear();
        messageField.clear();
    }

    private int port() {
        try {
            int p = Integer.parseInt(portField.getText().strip());
            if (p >= 1024 && p <= 65535) return p;
        } catch (NumberFormatException | NullPointerException ignored) {
            // fall through
        }
        Messages.problem(roomStatus, "Port must be a number from 1024 to 65535, for example 5555.");
        return -1;
    }

    /** IPv4 addresses of this computer that a friend on the same network can use. */
    static List<String> localAddresses() {
        List<String> out = new ArrayList<>();
        try {
            for (NetworkInterface n : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!n.isUp() || n.isLoopback()) continue;
                for (InetAddress a : Collections.list(n.getInetAddresses())) {
                    if (a instanceof Inet4Address) out.add(a.getHostAddress());
                }
            }
        } catch (IOException ignored) {
            // no list: only the same-computer address below
        }
        out.add("127.0.0.1 (same computer)");
        return out;
    }

    // ------------------------------------------------------------------ chat

    @FXML private void onSend() {
        String text = messageField.getText() == null ? "" : messageField.getText().strip();
        if (text.isEmpty() || room == null || room.peerName() == null) return;
        if (text.length() > 500) { Messages.problem(roomStatus, "A message can have at most 500 characters."); return; }
        try {
            room.sendChat(text);
            addLine(myName + ": " + text);
            messageField.clear();
        } catch (IOException | RuntimeException e) {
            Messages.problem(roomStatus, "Message not sent: " + e.getMessage());
        }
    }

    private void addLine(String line) {
        chatList.getItems().add(line);
        chatList.scrollTo(chatList.getItems().size() - 1);
    }

    // ------------------------------------------------------------------ call

    @FXML private void onCall() {
        if (!connected() || call != Call.IDLE) return;
        call = Call.CALLING;
        sendCall(LanRoom.CALL_REQUEST);
        callStatus.setText("Calling " + friendName() + "...");
        updateButtons();
    }

    @FXML private void onAccept() {
        if (call != Call.RINGING) return;
        sendCall(LanRoom.CALL_ACCEPT);
        startTalking();
    }

    @FXML private void onDecline() {
        if (call != Call.RINGING) return;
        sendCall(LanRoom.CALL_DECLINE);
        call = Call.IDLE;
        callStatus.setText("You declined the call.");
        updateButtons();
    }

    @FXML private void onHangUp() {
        if (call == Call.IDLE) return;
        sendCall(LanRoom.CALL_END);
        stopVoice();
        callStatus.setText("Call ended.");
        updateButtons();
    }

    @FXML private void onMute() {
        voice.setMuted(muteButton.isSelected());
    }

    private void startTalking() {
        call = Call.TALKING;
        try {
            voice.start(room.peerAddress());
            callStatus.setText("Talking with " + friendName() + ".");
        } catch (Exception e) {
            // two windows on one computer cannot both use the same sound port; the call itself still works
            callStatus.setText("Call connected with " + friendName() + ", but without sound here ("
                    + e.getMessage() + "). Sound needs two computers with a microphone.");
        }
        updateButtons();
    }

    private void stopVoice() {
        voice.stop();
        voice.setMuted(false);
        if (muteButton != null) muteButton.setSelected(false);
        call = Call.IDLE;
    }

    private void sendCall(int signal) {
        try {
            LanRoom r = room;
            if (r != null && r.peerName() != null) r.sendCall(signal);
        } catch (IOException e) {
            Messages.problem(roomStatus, "Friend did not get it: " + e.getMessage());
        }
    }

    // ------------------------------------------------------------------ buttons

    private void updateButtons() {
        boolean inRoom = room != null;
        boolean friend = connected();
        hostButton.setDisable(inRoom);
        joinButton.setDisable(inRoom);
        portField.setDisable(inRoom);
        leaveButton.setDisable(!inRoom);
        sendButton.setDisable(!friend);
        callButton.setDisable(!friend || call != Call.IDLE);
        acceptButton.setDisable(call != Call.RINGING);
        declineButton.setDisable(call != Call.RINGING);
        hangUpButton.setDisable(call == Call.IDLE || call == Call.RINGING);
        muteButton.setDisable(call != Call.TALKING);
    }

    // ------------------------------------------------------------------ network events (other threads)

    @Override public void onPeer(String name) {
        Platform.runLater(() -> {
            Messages.ok(roomStatus, name + " joined your room.");
            addLine("* " + name + " joined");
            games.forEach(NetGameView::onFriendJoined);
            updateButtons();
        });
    }

    @Override public void onLeft(String name) {
        Platform.runLater(() -> {
            addLine("* " + name + " left");
            if (call != Call.IDLE) { stopVoice(); callStatus.setText("Call ended: " + name + " left."); }
            LanRoom r = room;
            if (r != null && !r.isHost()) { room = null; r.close(); Messages.problem(roomStatus, name + " closed the room."); }
            games.forEach(NetGameView::refresh);
            updateButtons();
        });
    }

    @Override public void onChat(String name, String text) {
        Platform.runLater(() -> addLine(name + ": " + text));
    }

    @Override public void onCall(String name, int signal) {
        Platform.runLater(() -> {
            switch (signal) {
                case LanRoom.CALL_REQUEST -> {
                    if (call == Call.IDLE) { call = Call.RINGING; callStatus.setText(name + " is calling you."); }
                    else sendCall(LanRoom.CALL_DECLINE);
                }
                case LanRoom.CALL_ACCEPT -> { if (call == Call.CALLING) startTalking(); }
                case LanRoom.CALL_DECLINE -> { if (call == Call.CALLING) { call = Call.IDLE; callStatus.setText(name + " declined the call."); } }
                case LanRoom.CALL_END -> { stopVoice(); callStatus.setText(name + " ended the call."); }
                default -> { }
            }
            updateButtons();
        });
    }

    @Override public void onGame(String name, int game, int action, long value) {
        Platform.runLater(() -> games.stream().filter(g -> g.id() == game).forEach(g -> g.onRemote(action, value)));
    }

    @Override public void onError(String message) {
        Platform.runLater(() -> Messages.problem(roomStatus, message));
    }

    // ------------------------------------------------------------------ GameContext

    @Override public boolean connected() {
        LanRoom r = room;
        return r != null && r.peerName() != null;
    }

    @Override public boolean hosting() {
        LanRoom r = room;
        return r != null && r.isHost();
    }

    @Override public char mySymbol() { return hosting() ? 'X' : 'O'; }

    @Override public String friendName() {
        LanRoom r = room;
        return r == null || r.peerName() == null ? "friend" : r.peerName();
    }

    @Override public void send(int game, int action, long value) {
        try {
            LanRoom r = room;
            if (r != null && r.peerName() != null) r.sendGame(game, action, value);
        } catch (IOException e) {
            Messages.problem(roomStatus, "Move not sent: " + e.getMessage());
        }
    }

    @Override public void log(String text) {
        addLine("* " + text);
    }

    @Override public void gameOver(String game, char winner) {
        addLine("* " + game + ": " + (winner == 'D' ? "draw" : winner == mySymbol() ? "you won" : friendName() + " won"));
    }
}
