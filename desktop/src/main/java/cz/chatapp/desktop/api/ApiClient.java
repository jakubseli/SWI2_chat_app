package cz.chatapp.desktop.api;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JavaType;
import com.fasterxml.jackson.databind.ObjectMapper;
import cz.chatapp.desktop.model.ChatMessage;
import cz.chatapp.desktop.model.Room;
import cz.chatapp.desktop.model.Session;
import cz.chatapp.desktop.model.User;

import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;

/** The backend's REST API. Every call runs in the background and completes a future. */
public class ApiClient {
    private final String baseUrl;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json = new ObjectMapper()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    private volatile String token;

    public ApiClient(String baseUrl) {
        this.baseUrl = baseUrl;
    }

    /** Sent as the Authorization header from now on; null after logout. */
    public void setToken(String token) {
        this.token = token;
    }

    /** The plain WebSocket that Spring's SockJS endpoint offers next to the SockJS transports. */
    public URI webSocketUri() {
        return URI.create(baseUrl.replaceFirst("^http", "ws") + "/ws/websocket");
    }

    public CompletableFuture<Session> login(String username, String password) {
        return send("POST", "/api/auth/login", Map.of("username", username, "password", password), type(Session.class));
    }

    public CompletableFuture<Void> register(String username, String password) {
        return send("POST", "/api/auth/register", Map.of("username", username, "password", password), null);
    }

    public CompletableFuture<Session> loginAsGuest(String nickname) {
        return send("POST", "/api/auth/guest", Map.of("nickname", nickname), type(Session.class));
    }

    public CompletableFuture<Void> logout() {
        return send("POST", "/api/auth/logout", null, null);
    }

    public CompletableFuture<List<Room>> myRooms() {
        return send("GET", "/api/rooms", null, listOf(Room.class));
    }

    public CompletableFuture<List<Room>> allRooms() {
        return send("GET", "/api/rooms/all", null, listOf(Room.class));
    }

    public CompletableFuture<Room> createRoom(String name) {
        return send("POST", "/api/rooms", Map.of("name", name), type(Room.class));
    }

    public CompletableFuture<Room> joinRoom(int roomId) {
        return send("POST", "/api/rooms/" + roomId + "/join", null, type(Room.class));
    }

    public CompletableFuture<Void> leaveRoom(int roomId) {
        return send("POST", "/api/rooms/" + roomId + "/leave", null, null);
    }

    public CompletableFuture<Room> openDirectChat(String username) {
        return send("POST", "/api/rooms/direct", Map.of("username", username), type(Room.class));
    }

    public CompletableFuture<List<User>> users() {
        return send("GET", "/api/users", null, listOf(User.class));
    }

    public CompletableFuture<List<ChatMessage>> history(int roomId) {
        return send("GET", "/api/rooms/" + roomId + "/messages", null, listOf(ChatMessage.class));
    }

    /** Takes the messages waiting in this user's RabbitMQ queue. */
    public CompletableFuture<List<ChatMessage>> pickup() {
        return send("GET", "/api/queue", null, listOf(ChatMessage.class));
    }

    public ChatMessage parseMessage(String body) {
        return read(body, type(ChatMessage.class));
    }

    public String toJson(Object value) {
        try {
            return json.writeValueAsString(value);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** A sentence to show the user for a failed call. */
    public static String describe(Throwable error) {
        Throwable cause = unwrap(error);
        if (cause instanceof ApiException) {
            return cause.getMessage();
        }
        return "Cannot reach the server. Is the backend running?";
    }

    public static boolean isLoginExpired(Throwable error) {
        return unwrap(error) instanceof ApiException api && api.status() == 401;
    }

    // futures wrap the real failure in CompletionException or ExecutionException
    private static Throwable unwrap(Throwable error) {
        Throwable cause = error;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException) && cause.getCause() != null) {
            cause = cause.getCause();
        }
        return cause;
    }

    private <T> CompletableFuture<T> send(String method, String path, Object body, JavaType resultType) {
        HttpRequest.Builder request = HttpRequest.newBuilder(URI.create(baseUrl + path))
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(toJson(body)));
        String currentToken = token;
        if (currentToken != null) {
            request.header("Authorization", currentToken);
        }
        return http.sendAsync(request.build(), HttpResponse.BodyHandlers.ofString()).thenApply(response -> {
            if (response.statusCode() >= 400) {
                String text = response.body().isBlank() ? "Request failed (" + response.statusCode() + ")" : response.body();
                throw new ApiException(response.statusCode(), text);
            }
            return resultType == null ? null : read(response.body(), resultType);
        });
    }

    private <T> T read(String body, JavaType type) {
        try {
            return json.readValue(body, type);
        } catch (JsonProcessingException e) {
            throw new UncheckedIOException(e);
        }
    }

    private JavaType type(Class<?> type) {
        return json.getTypeFactory().constructType(type);
    }

    private JavaType listOf(Class<?> type) {
        return json.getTypeFactory().constructCollectionType(List.class, type);
    }
}
