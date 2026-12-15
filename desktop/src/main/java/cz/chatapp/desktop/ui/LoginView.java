package cz.chatapp.desktop.ui;

import cz.chatapp.desktop.api.ApiClient;
import cz.chatapp.desktop.model.Session;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Parent;
import javafx.scene.control.*;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/** Log in, sign up (then log in) or join as a guest. */
public class LoginView {
    private enum Mode { LOGIN, SIGNUP, GUEST }

    private final ApiClient api;
    private final Consumer<Session> onLogin;
    private final StackPane root = new StackPane();
    private final TextField username = new TextField();
    private final PasswordField password = new PasswordField();
    private final PasswordField repeated = new PasswordField();
    private final Label nameLabel = new Label("Username");
    private final Label passwordLabel = new Label("Password");
    private final Label repeatedLabel = new Label("Repeat password");
    private final Label guestHint = new Label("No account needed. Guests can chat in the Public room only.");
    private final Label message = new Label();
    private final Button submit = new Button();
    private Mode mode = Mode.LOGIN;

    public LoginView(ApiClient api, Consumer<Session> onLogin) {
        this.api = api;
        this.onLogin = onLogin;

        Label title = new Label("Chat");
        title.getStyleClass().add("title");
        Label subtitle = new Label("Talk in rooms or privately, on the web and on the desktop.");
        subtitle.getStyleClass().add("muted");
        subtitle.setWrapText(true);

        ToggleGroup modes = new ToggleGroup();
        HBox tabs = new HBox(modeButton("Log in", Mode.LOGIN, modes), modeButton("Sign up", Mode.SIGNUP, modes),
                modeButton("Guest", Mode.GUEST, modes));
        tabs.getStyleClass().add("segmented");
        modes.getToggles().get(0).setSelected(true);

        username.setPromptText("Username");
        password.setPromptText("Password");
        repeated.setPromptText("Repeat password");
        guestHint.getStyleClass().add("muted");
        guestHint.setWrapText(true);
        message.setWrapText(true);
        message.managedProperty().bind(message.visibleProperty());
        message.setVisible(false);
        submit.getStyleClass().add("primary");
        submit.setDefaultButton(true);
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setOnAction(e -> submit());

        VBox card = new VBox(10, title, subtitle, tabs, nameLabel, username, passwordLabel, password,
                repeatedLabel, repeated, guestHint, message, submit);
        card.getStyleClass().add("card");
        card.setMaxWidth(400);
        card.setMaxHeight(Region.USE_PREF_SIZE);
        for (var node : card.getChildren()) {
            node.managedProperty().bind(node.visibleProperty());
        }
        VBox.setMargin(tabs, new Insets(8, 0, 8, 0));
        VBox.setMargin(submit, new Insets(8, 0, 0, 0));

        root.getChildren().add(card);
        root.setAlignment(Pos.CENTER);
        root.getStyleClass().add("login");
        showMode(Mode.LOGIN);
    }

    public Parent root() {
        return root;
    }

    /** E.g. "Your login expired" after the server refused the old login. */
    public void showMessage(String text) {
        showError(text);
    }

    private ToggleButton modeButton(String text, Mode target, ToggleGroup group) {
        ToggleButton button = new ToggleButton(text);
        button.setToggleGroup(group);
        button.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(button, Priority.ALWAYS);
        button.setOnAction(e -> {
            button.setSelected(true); // a segmented control never has nothing selected
            showMode(target);
        });
        return button;
    }

    private void showMode(Mode next) {
        mode = next;
        boolean guest = mode == Mode.GUEST;
        nameLabel.setText(guest ? "Nickname" : "Username");
        username.setPromptText(guest ? "Nickname" : "Username");
        passwordLabel.setVisible(!guest);
        password.setVisible(!guest);
        repeatedLabel.setVisible(mode == Mode.SIGNUP);
        repeated.setVisible(mode == Mode.SIGNUP);
        guestHint.setVisible(guest);
        submit.setText(switch (mode) {
            case LOGIN -> "Log in";
            case SIGNUP -> "Create account";
            case GUEST -> "Join as guest";
        });
        message.setVisible(false);
        username.requestFocus();
    }

    private String problem() {
        if (username.getText().isBlank()) return mode == Mode.GUEST ? "Choose a nickname" : "Enter your username";
        if (mode == Mode.GUEST) return null;
        if (password.getText().isEmpty()) return "Enter your password";
        if (mode == Mode.SIGNUP && !password.getText().equals(repeated.getText())) return "The passwords do not match";
        return null;
    }

    private void submit() {
        String found = problem();
        if (found != null) {
            showError(found);
            return;
        }
        message.setVisible(false);
        submit.setDisable(true);

        String name = username.getText().trim();
        String secret = password.getText();
        CompletableFuture<Session> login = switch (mode) {
            case GUEST -> api.loginAsGuest(name);
            case LOGIN -> api.login(name, secret);
            case SIGNUP -> api.register(name, secret).thenCompose(done -> api.login(name, secret));
        };
        Fx.then(login, onLogin, error -> {
            submit.setDisable(false);
            showError(ApiClient.describe(error));
        });
    }

    private void showError(String text) {
        message.setText(text);
        message.getStyleClass().setAll("label", "error-box");
        message.setVisible(true);
    }
}
