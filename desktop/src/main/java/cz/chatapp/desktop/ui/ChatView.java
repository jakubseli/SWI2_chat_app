package cz.chatapp.desktop.ui;

import cz.chatapp.desktop.api.ApiClient;
import cz.chatapp.desktop.api.StompClient;
import cz.chatapp.desktop.model.ChatMessage;
import cz.chatapp.desktop.model.Inbox;
import cz.chatapp.desktop.model.Room;
import cz.chatapp.desktop.model.Session;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import javafx.stage.Window;
import javafx.util.Duration;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.FormatStyle;
import java.util.*;
import java.util.function.Consumer;

/**
 * The main window: rooms and direct chats on the left, the open chat on the right.
 * <p>
 * How messages arrive: the server puts each message into the RabbitMQ queue of every member
 * and nudges connected clients over the WebSocket; the client then picks its queue up (GET /api/queue).
 * Guests have no queue, so they read Public messages straight from the WebSocket.
 */
public class ChatView {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    private static final DateTimeFormatter FULL = DateTimeFormatter.ofLocalizedDateTime(FormatStyle.MEDIUM);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofLocalizedDate(FormatStyle.LONG);
    private static final long GROUP_GAP_MINUTES = 5; // messages closer than this from one sender share a header

    private final ApiClient api;
    private final Session session;
    private final Consumer<String> onSessionEnd;
    private final Inbox inbox = new Inbox();
    private final Set<Integer> historyLoaded = new HashSet<>();

    private final ObservableList<Room> groupRooms = FXCollections.observableArrayList();
    private final ObservableList<Room> directRooms = FXCollections.observableArrayList();
    private final ObservableList<ChatMessage> shownMessages = FXCollections.observableArrayList();
    private final ListView<Room> groupList = new ListView<>(groupRooms);
    private final ListView<Room> directList = new ListView<>(directRooms);
    private final ListView<ChatMessage> messageList = new ListView<>(shownMessages);

    private final Label roomTitle = new Label();
    private final Label roomSubtitle = new Label();
    private final Label connectionStatus = new Label("Reconnecting…");
    private final Button leaveButton = new Button("Leave room");
    private final Label emptyHint = new Label("No messages yet. Say hi!");
    private final TextArea composer = new TextArea();
    private final Button sendButton = new Button("Send");
    private final Label toast = new Label();
    private final PauseTransition toastTimer = new PauseTransition(Duration.seconds(6));
    private final BorderPane root = new BorderPane();

    private StompClient stomp;
    private Room activeRoom;

    /** @param onSessionEnd called with a reason to show on the login screen, or null after a normal logout */
    public ChatView(ApiClient api, Session session, Consumer<String> onSessionEnd) {
        this.api = api;
        this.session = session;
        this.onSessionEnd = onSessionEnd;
        root.setLeft(buildSidebar());
        root.setCenter(buildChatArea());
    }

    public Parent root() {
        return root;
    }

    public void start() {
        reloadRooms();
        stomp = new StompClient(api.webSocketUri(), session.token(), new StompClient.Handler() {
            @Override
            public void onConnected() {
                Platform.runLater(ChatView.this::onConnected);
            }

            @Override
            public void onDisconnected() {
                Platform.runLater(() -> setConnected(false));
            }

            @Override
            public void onRefused(String message) {
                Platform.runLater(() -> onSessionEnd.accept("Your login expired. Please log in again."));
            }
        });
        stomp.connect();
    }

    public void stop() {
        if (stomp != null) {
            stomp.close();
        }
    }

    // ---------- layout ----------

    private Node buildSidebar() {
        Label name = new Label(session.username());
        name.getStyleClass().add("user-name");
        Label kind = new Label(session.guest() ? "Guest" : "Signed in");
        kind.getStyleClass().add("muted");
        Button logout = iconButton("⏻", "Log out");
        logout.setOnAction(e -> logout());
        HBox user = new HBox(10, Avatars.of(session.username(), 38), new VBox(name, kind), spacer(), logout);
        user.setAlignment(Pos.CENTER_LEFT);
        user.getStyleClass().add("user-box");

        for (ListView<Room> list : List.of(groupList, directList)) {
            list.getStyleClass().add("room-list");
            list.setCellFactory(view -> new RoomCell());
            list.getSelectionModel().selectedItemProperty().addListener((obs, old, room) -> {
                if (room != null) {
                    (list == groupList ? directList : groupList).getSelectionModel().clearSelection();
                    openRoom(room);
                }
            });
        }
        groupList.setPrefHeight(220);
        VBox.setVgrow(directList, Priority.ALWAYS);

        VBox sidebar = new VBox(user, new Separator(),
                sectionHeader("ROOMS", "Join or create a room", () -> RoomDialogs.showRooms(this)),
                groupList);
        if (session.guest()) {
            Label hint = new Label("You are a guest. Log out and sign up to create rooms and send direct messages.");
            hint.setWrapText(true);
            hint.getStyleClass().add("info-box");
            VBox.setVgrow(groupList, Priority.ALWAYS);
            VBox.setMargin(hint, new Insets(10));
            sidebar.getChildren().add(hint);
        } else {
            sidebar.getChildren().addAll(
                    sectionHeader("DIRECT MESSAGES", "New direct message", () -> RoomDialogs.showDirect(this)),
                    directList);
        }
        sidebar.getStyleClass().add("sidebar");
        sidebar.setPrefWidth(270);
        return sidebar;
    }

    private Node sectionHeader(String title, String addTooltip, Runnable onAdd) {
        Label label = new Label(title);
        label.getStyleClass().add("section-title");
        HBox header = new HBox(label, spacer());
        header.setAlignment(Pos.CENTER_LEFT);
        header.setPadding(new Insets(14, 12, 4, 16));
        if (!session.guest()) {
            Button add = iconButton("+", addTooltip);
            add.setOnAction(e -> onAdd.run());
            header.getChildren().add(add);
        }
        return header;
    }

    private Node buildChatArea() {
        roomTitle.getStyleClass().add("room-title");
        roomSubtitle.getStyleClass().add("muted");
        connectionStatus.getStyleClass().add("status");
        connectionStatus.managedProperty().bind(connectionStatus.visibleProperty());
        leaveButton.managedProperty().bind(leaveButton.visibleProperty());
        leaveButton.setOnAction(e -> leaveRoom(activeRoom));
        HBox header = new HBox(12, new VBox(2, roomTitle, roomSubtitle), spacer(), connectionStatus, leaveButton);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("chat-header");

        messageList.getStyleClass().add("messages");
        messageList.setCellFactory(view -> new MessageCell());
        messageList.setFocusTraversable(false);
        emptyHint.getStyleClass().add("muted");
        emptyHint.visibleProperty().bind(javafx.beans.binding.Bindings.isEmpty(shownMessages));
        emptyHint.setMouseTransparent(true);
        StackPane messages = new StackPane(messageList, emptyHint);
        VBox.setVgrow(messages, Priority.ALWAYS);

        composer.setWrapText(true);
        composer.setPrefRowCount(2);
        composer.textProperty().addListener((obs, old, text) -> updateSendButton());
        // Enter sends, Shift+Enter starts a new line
        composer.addEventFilter(javafx.scene.input.KeyEvent.KEY_PRESSED, e -> {
            if (e.getCode() == KeyCode.ENTER) {
                e.consume();
                if (e.isShiftDown()) {
                    composer.insertText(composer.getCaretPosition(), "\n");
                } else {
                    sendMessage();
                }
            }
        });
        sendButton.getStyleClass().add("primary");
        sendButton.setOnAction(e -> sendMessage());
        HBox.setHgrow(composer, Priority.ALWAYS);
        HBox composerBox = new HBox(10, composer, sendButton);
        composerBox.setAlignment(Pos.BOTTOM_CENTER);
        composerBox.getStyleClass().add("composer");

        toast.getStyleClass().add("toast");
        toast.setWrapText(true);
        toast.setVisible(false);
        toast.setOnMouseClicked(e -> toast.setVisible(false));
        toastTimer.setOnFinished(e -> toast.setVisible(false));
        StackPane.setAlignment(toast, Pos.BOTTOM_CENTER);
        StackPane.setMargin(toast, new Insets(0, 0, 90, 0));

        VBox chat = new VBox(header, messages, composerBox);
        setConnected(false);
        return new StackPane(chat, toast);
    }

    // ---------- rooms ----------

    private void reloadRooms() {
        Fx.then(api.myRooms(), rooms -> {
            List<Room> sorted = new ArrayList<>(rooms);
            // Public first, then by name
            sorted.sort(Comparator.comparing((Room r) -> !r.isPublic()).thenComparing(Room::name, String.CASE_INSENSITIVE_ORDER));
            groupRooms.setAll(sorted.stream().filter(r -> !r.direct()).toList());
            directRooms.setAll(sorted.stream().filter(Room::direct).toList());
            Room toOpen = activeRoom != null && sorted.contains(activeRoom) ? activeRoom
                    : sorted.stream().filter(Room::isPublic).findFirst().orElse(sorted.isEmpty() ? null : sorted.get(0));
            if (toOpen != null) {
                select(toOpen);
            }
        }, this::fail);
    }

    /** Shows a room that was joined, created or started in a dialog. */
    void addAndOpen(Room room) {
        ObservableList<Room> list = room.direct() ? directRooms : groupRooms;
        if (!list.contains(room)) {
            list.add(room);
        }
        select(room);
    }

    private void select(Room room) {
        (room.direct() ? directList : groupList).getSelectionModel().select(room);
    }

    private void openRoom(Room room) {
        activeRoom = room;
        roomTitle.setText(room.direct() ? room.name() : "# " + room.name());
        roomSubtitle.setText(room.direct() ? "Direct message" : room.isPublic() ? "Everyone, guests included" : "Group room");
        leaveButton.setVisible(!room.direct() && !room.isPublic());
        composer.setPromptText("Message " + room.name());
        composer.clear();
        showActiveRoom();
        composer.requestFocus();

        if (historyLoaded.add(room.roomId())) {
            Fx.then(api.history(room.roomId()), this::addMessages, error -> {
                historyLoaded.remove(room.roomId());
                fail(error);
            });
        }
    }

    private void leaveRoom(Room room) {
        Fx.then(api.leaveRoom(room.roomId()), done -> {
            inbox.forget(room.roomId());
            historyLoaded.remove(room.roomId()); // joining again reloads the history
            activeRoom = null;
            groupRooms.remove(room);
            groupRooms.stream().filter(Room::isPublic).findFirst().ifPresent(this::select);
        }, this::fail);
    }

    // ---------- messages ----------

    private void onConnected() {
        setConnected(true);
        stomp.subscribe("/chatroom/public", body -> Platform.runLater(() -> {
            if (session.guest()) {
                addMessages(List.of(api.parseMessage(body)));
            } else {
                pickup();
            }
        }));
        stomp.subscribe("/user/queue/notify", body -> Platform.runLater(this::pickup));
        // the server explains here why it refused one of our messages
        stomp.subscribe("/user/queue/errors", body -> Platform.runLater(() -> showToast(body)));
        pickup(); // whatever arrived while we were away
    }

    private void pickup() {
        if (!session.guest()) {
            Fx.then(api.pickup(), this::addMessages, this::fail);
        }
    }

    private void addMessages(List<ChatMessage> messages) {
        Set<Integer> changed = inbox.add(messages);
        if (activeRoom != null && changed.contains(activeRoom.roomId())) {
            showActiveRoom();
        }
        groupList.refresh();
        directList.refresh();
        // a message from a chat we don't know yet: someone started a direct chat with us
        boolean unknownRoom = changed.stream().anyMatch(id ->
                groupRooms.stream().noneMatch(r -> r.roomId() == id) && directRooms.stream().noneMatch(r -> r.roomId() == id));
        if (unknownRoom) {
            reloadRooms();
        }
    }

    private void showActiveRoom() {
        shownMessages.setAll(inbox.messages(activeRoom.roomId()));
        inbox.markRead(activeRoom.roomId());
        if (!shownMessages.isEmpty()) {
            messageList.scrollTo(shownMessages.size() - 1);
        }
        groupList.refresh();
        directList.refresh();
    }

    private void sendMessage() {
        String text = composer.getText();
        if (activeRoom == null || text.isBlank() || text.length() > ChatMessage.MAX_LENGTH) {
            return;
        }
        String json = api.toJson(Map.of("roomId", activeRoom.roomId(), "content", text));
        if (stomp.sendJson("/app/message", json)) {
            composer.clear();
        }
    }

    // ---------- status ----------

    private void setConnected(boolean connected) {
        connectionStatus.setVisible(!connected);
        updateSendButton();
    }

    private void updateSendButton() {
        String text = composer.getText();
        boolean connected = stomp != null && stomp.isConnected();
        sendButton.setDisable(!connected || text.isBlank() || text.length() > ChatMessage.MAX_LENGTH);
    }

    private void logout() {
        api.logout(); // log out here even if the server cannot be reached
        onSessionEnd.accept(null);
    }

    /** A failed call: back to the login screen if the login expired, otherwise a message. */
    void fail(Throwable error) {
        if (ApiClient.isLoginExpired(error)) {
            onSessionEnd.accept("Your login expired. Please log in again.");
        } else {
            showToast(ApiClient.describe(error));
        }
    }

    private void showToast(String text) {
        toast.setText(text);
        toast.setVisible(true);
        toastTimer.playFromStart();
    }

    // ---------- for RoomDialogs ----------

    ApiClient api() {
        return api;
    }

    Session session() {
        return session;
    }

    boolean isMember(Room room) {
        return groupRooms.contains(room) || directRooms.contains(room);
    }

    Window window() {
        return root.getScene().getWindow();
    }

    // ---------- small helpers ----------

    private static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    private static Button iconButton(String symbol, String tooltip) {
        Button button = new Button(symbol);
        button.getStyleClass().add("icon");
        button.setTooltip(new Tooltip(tooltip));
        return button;
    }

    private final class RoomCell extends ListCell<Room> {
        @Override
        protected void updateItem(Room room, boolean empty) {
            super.updateItem(room, empty);
            setText(null);
            if (empty || room == null) {
                setGraphic(null);
                return;
            }
            Node icon;
            if (room.direct()) {
                icon = Avatars.of(room.name(), 26);
            } else {
                Label hash = new Label("#");
                hash.getStyleClass().add("room-hash");
                hash.setMinWidth(26);
                hash.setAlignment(Pos.CENTER);
                icon = hash;
            }
            Label name = new Label(room.name());
            int unread = activeRoom != null && activeRoom.roomId() == room.roomId()
                    ? 0 : inbox.unread(room.roomId(), session.username());
            HBox row = new HBox(10, icon, name, spacer());
            if (unread > 0) {
                name.getStyleClass().add("unread");
                Label badge = new Label(unread > 99 ? "99+" : String.valueOf(unread));
                badge.getStyleClass().add("badge");
                row.getChildren().add(badge);
            }
            row.setAlignment(Pos.CENTER_LEFT);
            setGraphic(row);
        }
    }

    private final class MessageCell extends ListCell<ChatMessage> {
        MessageCell() {
            setPrefWidth(0); // lets the bubbles wrap instead of widening the list
        }

        @Override
        protected void updateItem(ChatMessage message, boolean empty) {
            super.updateItem(message, empty);
            setText(null);
            if (empty || message == null) {
                setGraphic(null);
                return;
            }
            ChatMessage previous = getIndex() > 0 ? getListView().getItems().get(getIndex() - 1) : null;
            ZonedDateTime time = message.time().atZone(ZoneId.systemDefault());
            LocalDate day = time.toLocalDate();
            boolean newDay = previous == null || !previous.time().atZone(ZoneId.systemDefault()).toLocalDate().equals(day);
            boolean continued = !newDay && previous.senderName().equals(message.senderName())
                    && java.time.Duration.between(previous.time(), message.time()).toMinutes() < GROUP_GAP_MINUTES;
            boolean mine = message.senderName().equals(session.username());

            Label bubble = new Label(message.content());
            bubble.setWrapText(true);
            bubble.getStyleClass().addAll("bubble", mine ? "mine" : "theirs");
            bubble.maxWidthProperty().bind(getListView().widthProperty().multiply(0.6));
            bubble.setTooltip(new Tooltip(FULL.format(time)));

            VBox body = new VBox(4);
            body.setAlignment(mine ? Pos.TOP_RIGHT : Pos.TOP_LEFT);
            if (!continued) {
                HBox meta = new HBox(6);
                meta.setAlignment(Pos.CENTER_LEFT);
                if (!mine) {
                    Label sender = new Label(message.senderName());
                    sender.getStyleClass().add("sender");
                    meta.getChildren().add(sender);
                }
                if (message.senderGuest()) {
                    Label guest = new Label("guest");
                    guest.getStyleClass().add("guest-tag");
                    meta.getChildren().add(guest);
                }
                Label clock = new Label(TIME.format(time));
                clock.getStyleClass().add("time");
                meta.getChildren().add(clock);
                body.getChildren().add(meta);
            }
            body.getChildren().add(bubble);

            HBox row = new HBox(10);
            row.setAlignment(mine ? Pos.TOP_RIGHT : Pos.TOP_LEFT);
            if (!mine) {
                Region gap = new Region();
                gap.setMinWidth(36);
                row.getChildren().add(continued ? gap : Avatars.of(message.senderName(), 36));
            }
            row.getChildren().add(body);

            VBox cell = new VBox(row);
            if (newDay) {
                cell.getChildren().add(0, daySeparator(day));
            }
            cell.setPadding(new Insets(continued ? 2 : 10, 20, 2, 20));
            setGraphic(cell);
        }

        private Node daySeparator(LocalDate day) {
            LocalDate today = LocalDate.now();
            String text = day.equals(today) ? "Today" : day.equals(today.minusDays(1)) ? "Yesterday" : DAY.format(day);
            Label label = new Label(text);
            label.getStyleClass().add("time");
            Separator left = new Separator();
            Separator right = new Separator();
            HBox.setHgrow(left, Priority.ALWAYS);
            HBox.setHgrow(right, Priority.ALWAYS);
            HBox separator = new HBox(10, left, label, right);
            separator.setAlignment(Pos.CENTER);
            separator.setPadding(new Insets(6, 0, 6, 0));
            return separator;
        }
    }
}
