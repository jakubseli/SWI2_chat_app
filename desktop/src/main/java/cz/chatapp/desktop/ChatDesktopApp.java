package cz.chatapp.desktop;

import cz.chatapp.desktop.api.ApiClient;
import cz.chatapp.desktop.model.Session;
import cz.chatapp.desktop.ui.ChatView;
import cz.chatapp.desktop.ui.LoginView;
import javafx.application.Application;
import javafx.scene.Parent;
import javafx.scene.Scene;
import javafx.stage.Stage;

/** The desktop client. Start the backend first, then: ./mvnw javafx:run */
public class ChatDesktopApp extends Application {
    // where the Spring Boot backend runs; change with -Dchat.server=http://host:port
    private static final String SERVER = System.getProperty("chat.server", "http://localhost:8081");

    private final ApiClient api = new ApiClient(SERVER);
    private Stage stage;
    private ChatView chat;

    @Override
    public void start(Stage stage) {
        this.stage = stage;
        stage.setTitle("Chat");
        stage.setMinWidth(760);
        stage.setMinHeight(520);
        showLogin(null);
        stage.show();
    }

    @Override
    public void stop() {
        if (chat != null) {
            chat.stop();
        }
    }

    /** @param message why the user is back here (e.g. the login expired), or null */
    private void showLogin(String message) {
        if (chat != null) {
            chat.stop();
            chat = null;
        }
        api.setToken(null);
        LoginView login = new LoginView(api, this::showChat);
        if (message != null) {
            login.showMessage(message);
        }
        show(login.root());
    }

    private void showChat(Session session) {
        api.setToken(session.token());
        chat = new ChatView(api, session, this::showLogin);
        show(chat.root());
        chat.start();
    }

    private void show(Parent root) {
        if (stage.getScene() == null) {
            Scene scene = new Scene(root, 1040, 700);
            scene.getStylesheets().add(getClass().getResource("/chat.css").toExternalForm());
            stage.setScene(scene);
        } else {
            stage.getScene().setRoot(root);
        }
    }

    public static void main(String[] args) {
        launch(args);
    }
}
