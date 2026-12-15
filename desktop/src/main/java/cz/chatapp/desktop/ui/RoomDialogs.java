package cz.chatapp.desktop.ui;

import cz.chatapp.desktop.api.ApiClient;
import cz.chatapp.desktop.model.Room;
import cz.chatapp.desktop.model.User;
import javafx.collections.FXCollections;
import javafx.collections.ObservableList;
import javafx.collections.transformation.FilteredList;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.geometry.Pos;

import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/** "Join or create a room" and "New direct message". */
final class RoomDialogs {
    private RoomDialogs() {
    }

    static void showRooms(ChatView chat) {
        ObservableList<Room> rooms = FXCollections.observableArrayList();
        FilteredList<Room> matches = new FilteredList<>(rooms);
        TextField search = new TextField();
        search.setPromptText("Find or create a room");
        Button create = new Button();
        create.getStyleClass().add("primary");
        create.setMaxWidth(Double.MAX_VALUE);
        create.managedProperty().bind(create.visibleProperty());
        create.setVisible(false);

        ListView<Room> list = new ListView<>(matches);
        list.getStyleClass().add("room-list");
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(Room room, boolean empty) {
                super.updateItem(room, empty);
                if (empty || room == null) {
                    setGraphic(null);
                    setText(null);
                } else {
                    setText("# " + room.name() + (chat.isMember(room) ? "   (joined)" : "   (click to join)"));
                }
            }
        });

        Dialog<Void> dialog = dialog(chat, "Rooms", search, create, list);
        Label error = (Label) dialog.getDialogPane().lookup(".error-text");
        Function<CompletableFuture<Room>, Void> open = call -> {
            Fx.then(call, room -> {
                chat.addAndOpen(room);
                dialog.close();
            }, failure -> showError(error, failure));
            return null;
        };

        search.textProperty().addListener((obs, old, text) -> {
            String name = text.trim();
            matches.setPredicate(room -> room.name().toLowerCase().contains(name.toLowerCase()));
            boolean exists = rooms.stream().anyMatch(room -> room.name().equalsIgnoreCase(name));
            create.setText("Create “" + name + "”");
            create.setVisible(!name.isEmpty() && !exists);
        });
        create.setOnAction(e -> open.apply(chat.api().createRoom(search.getText().trim())));
        Runnable choose = () -> {
            Room room = list.getSelectionModel().getSelectedItem();
            if (room != null) {
                open.apply(chat.isMember(room)
                        ? CompletableFuture.completedFuture(room)
                        : chat.api().joinRoom(room.roomId()));
            }
        };
        list.setOnMouseClicked(e -> choose.run());
        list.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) choose.run();
        });

        Fx.then(chat.api().allRooms(), rooms::setAll, failure -> showError(error, failure));
        dialog.show();
        search.requestFocus();
    }

    static void showDirect(ChatView chat) {
        ObservableList<User> users = FXCollections.observableArrayList();
        FilteredList<User> matches = new FilteredList<>(users);
        TextField search = new TextField();
        search.setPromptText("Search people");
        ListView<User> list = new ListView<>(matches);
        list.getStyleClass().add("room-list");
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(User user, boolean empty) {
                super.updateItem(user, empty);
                setText(null);
                if (empty || user == null) {
                    setGraphic(null);
                } else {
                    HBox row = new HBox(10, Avatars.of(user.username(), 26), new Label(user.username()));
                    row.setAlignment(Pos.CENTER_LEFT);
                    setGraphic(row);
                }
            }
        });

        Dialog<Void> dialog = dialog(chat, "New direct message", search, list);
        Label error = (Label) dialog.getDialogPane().lookup(".error-text");
        search.textProperty().addListener((obs, old, text) ->
                matches.setPredicate(user -> user.username().toLowerCase().contains(text.trim().toLowerCase())));
        Runnable choose = () -> {
            User user = list.getSelectionModel().getSelectedItem();
            if (user != null) {
                Fx.then(chat.api().openDirectChat(user.username()), room -> {
                    chat.addAndOpen(room);
                    dialog.close();
                }, failure -> showError(error, failure));
            }
        };
        list.setOnMouseClicked(e -> choose.run());
        list.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) choose.run();
        });

        String me = chat.session().username();
        Fx.then(chat.api().users(),
                all -> users.setAll(all.stream().filter(user -> !user.username().equals(me)).toList()),
                failure -> showError(error, failure));
        dialog.show();
        search.requestFocus();
    }

    private static Dialog<Void> dialog(ChatView chat, String title, javafx.scene.Node... content) {
        Label error = new Label();
        error.getStyleClass().add("error-text");
        error.setWrapText(true);
        error.managedProperty().bind(error.visibleProperty());
        error.setVisible(false);

        VBox box = new VBox(10, content);
        box.getChildren().add(error);
        box.setPrefSize(380, 380);

        Dialog<Void> dialog = new Dialog<>();
        dialog.initOwner(chat.window());
        dialog.setTitle(title);
        dialog.setHeaderText(null);
        dialog.getDialogPane().setContent(box);
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        dialog.getDialogPane().getStylesheets().addAll(chat.window().getScene().getStylesheets());
        return dialog;
    }

    private static void showError(Label error, Throwable failure) {
        error.setText(ApiClient.describe(failure));
        error.setVisible(true);
    }
}
