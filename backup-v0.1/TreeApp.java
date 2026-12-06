package kg.ec.treecommunity;

import java.io.IOException;
import java.net.*;
import java.util.stream.Collectors;
import kg.ec.treecommunity.lan.LanRoom;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;

public final class TreeApp extends Application {
    private LanRoom room;
    private int session;
    private String myName;
    private final TextField name = new TextField("Edo");
    private final TextField address = new TextField("127.0.0.1");
    private final TextField port = new TextField("4545");
    private final TextField code = new TextField();
    private final TextField message = new TextField();
    private final TextArea history = new TextArea();
    private final Label status = new Label("Create a room or join a friend on the same Wi-Fi.");
    private final Button host = new Button("Host");
    private final Button join = new Button("Join");
    private final Button leave = new Button("Leave");
    private final Button send = new Button("Send");
    private final Button water = new Button("Water tree");

    @Override public void start(Stage stage) {
        Label title = new Label("Tree Community");
        title.setStyle("-fx-font-size: 30; -fx-font-weight: bold; -fx-text-fill: #194737;");
        status.setWrapText(true);
        code.setPromptText("4 digits");
        message.setPromptText("Write a message");
        history.setEditable(false); history.setWrapText(true);
        HBox row = new HBox(8, message, send, water);
        HBox.setHgrow(message, Priority.ALWAYS);
        GridPane fields = new GridPane();
        fields.setHgap(8); fields.setVgap(8);
        fields.addRow(0, new Label("Name"), name, new Label("Host IP"), address);
        fields.addRow(1, new Label("Port"), port, new Label("Code"), code);
        VBox base = new VBox(12, title, fields, new HBox(8, host, join, leave), status, history, row);
        base.setPadding(new Insets(20)); base.setStyle("-fx-background-color: #f2f8f3;");
        VBox.setVgrow(history, Priority.ALWAYS);
        host.setOnAction(e -> connect(true)); join.setOnAction(e -> connect(false));
        leave.setOnAction(e -> reset());
        send.setOnAction(e -> send()); message.setOnAction(e -> send());
        water.setOnAction(e -> doWater());
        controls(false, false);
        stage.setTitle("Tree Community | LAN Starter");
        stage.setScene(new Scene(base, 680, 475));
        stage.setMinWidth(570); stage.setMinHeight(395); stage.show();
    }

    private void connect(boolean hosting) {
        final String chosenName = name.getText().strip();
        final String target = address.getText();
        final String entered = code.getText().strip();
        final int selectedPort;
        try {
            selectedPort = Integer.parseInt(port.getText().strip());
            if (selectedPort < 1 || selectedPort > 65535) throw new NumberFormatException();
        } catch (NumberFormatException e) {
            status.setText("Enter a port from 1 to 65535."); return;
        }
        final int id = ++session;
        status.setText(hosting ? "Starting local room..." : "Connecting...");
        controls(true, false);
        Thread worker = new Thread(() -> {
            try {
                LanRoom created = hosting
                    ? LanRoom.host(chosenName, selectedPort, listener(id, true))
                    : LanRoom.join(target, selectedPort, chosenName, entered, listener(id, false));
                String ips = hosting ? localAddresses() : "";
                Platform.runLater(() -> {
                    if (id != session) { created.close(); return; }
                    room = created; myName = chosenName;
                    String friend = created.peerName();
                    status.setText(hosting
                        ? "Host IP: " + ips + " | Port: " + created.port() + " | Code: " + created.code()
                        : friend == null ? "Host disconnected." : "Connected to " + friend);
                    controls(true, friend != null);
                });
            } catch (IOException | IllegalArgumentException e) {
                ui(id, () -> { status.setText("Connection: " + e.getMessage()); controls(false, false); });
            }
        }, "tree-connect");
        worker.setDaemon(true); worker.start();
    }

    private LanRoom.Listener listener(int id, boolean hosting) {
        return new LanRoom.Listener() {
            public void onPeer(String guest) { ui(id, () -> { log(guest + " joined."); controls(true, true); }); }
            public void onLeft(String guest) { ui(id, () -> {
                log(guest + " disconnected.");
                if (hosting) controls(true, false);
                else { if (room != null) room.close(); room = null; status.setText("Host disconnected. You can join again."); controls(false, false); }
            }); }
            public void onChat(String author, String text) { ui(id, () -> log(author + ": " + text)); }
            public void onWater(String author) { ui(id, () -> log(author + " watered the tree.")); }
            public void onError(String text) { ui(id, () -> log("Network: " + text)); }
        };
    }
    private void controls(boolean active, boolean connected) {
        host.setDisable(active); join.setDisable(active); leave.setDisable(!active);
        name.setDisable(active); port.setDisable(active); address.setDisable(active); code.setDisable(active);
        send.setDisable(!connected); water.setDisable(!connected); message.setDisable(!connected);
    }
    private void send() {
        if (room == null || message.getText().isBlank()) return;
        try { String text = message.getText().strip(); room.sendChat(text); log(myName + ": " + text); message.clear(); }
        catch (IOException | IllegalArgumentException e) { log(e.getMessage()); }
    }
    private void doWater() {
        if (room == null) return;
        try { room.water(); log(myName + " watered the tree."); }
        catch (IOException e) { log(e.getMessage()); }
    }
    private void reset() {
        ++session;
        if (room != null) { room.close(); room = null; }
        controls(false, false);
        status.setText("Create a room or join a friend on the same Wi-Fi.");
    }
    @Override public void stop() { if (room != null) room.close(); }
    private void log(String text) { history.appendText(text + "\n"); }
    private void ui(int id, Runnable action) { Platform.runLater(() -> { if (session == id) action.run(); }); }
    private static String localAddresses() {
        try {
            return NetworkInterface.networkInterfaces()
                .filter(n -> { try { return n.isUp() && !n.isLoopback(); } catch (SocketException ex) { return false; } })
                .flatMap(NetworkInterface::inetAddresses)
                .filter(i -> i instanceof Inet4Address && !i.isLinkLocalAddress())
                .map(InetAddress::getHostAddress).distinct().collect(Collectors.joining(", "));
        } catch (SocketException e) { return "(check ipconfig)"; }
    }
    public static void main(String[] args) { launch(args); }
}
