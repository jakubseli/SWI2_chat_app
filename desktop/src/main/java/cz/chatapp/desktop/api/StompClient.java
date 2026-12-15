package cz.chatapp.desktop.api;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.WebSocket;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

/**
 * STOMP over the JDK's own WebSocket client: connects with the login token, reconnects after
 * a lost connection, and hands each subscription's message bodies to its listener.
 * Callbacks run on a WebSocket thread, not the JavaFX thread.
 */
public class StompClient implements WebSocket.Listener {
    private static final long RECONNECT_SECONDS = 3;

    public interface Handler {
        /** Connected (again): subscriptions are gone after a reconnect, so subscribe here. */
        void onConnected();

        void onDisconnected();

        /** The server refused the connection, e.g. because the login expired. No reconnect follows. */
        void onRefused(String message);
    }

    private final URI uri;
    private final String token;
    private final Handler handler;
    private final HttpClient http = HttpClient.newHttpClient();
    private final Map<String, Consumer<String>> subscriptions = new ConcurrentHashMap<>();
    private final AtomicInteger nextSubscriptionId = new AtomicInteger();
    private final ScheduledExecutorService reconnects = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "stomp-reconnect");
        thread.setDaemon(true);
        return thread;
    });
    private final StringBuilder partialMessage = new StringBuilder();

    private volatile WebSocket socket;
    private volatile boolean connected;
    private volatile boolean closed;
    // the JDK WebSocket allows one send at a time, so each send waits for the previous one
    private CompletableFuture<?> lastSend = CompletableFuture.completedFuture(null);

    public StompClient(URI uri, String token, Handler handler) {
        this.uri = uri;
        this.token = token;
        this.handler = handler;
    }

    public void connect() {
        http.newWebSocketBuilder().buildAsync(uri, this).whenComplete((webSocket, error) -> {
            if (error != null) {
                connectionLost();
            }
        });
    }

    public boolean isConnected() {
        return connected;
    }

    public void subscribe(String destination, Consumer<String> listener) {
        String id = "sub-" + nextSubscriptionId.getAndIncrement();
        subscriptions.put(id, listener);
        send(new StompFrame("SUBSCRIBE", Map.of("id", id, "destination", destination), ""));
    }

    /** @return false when not connected, so the caller can keep the message */
    public boolean sendJson(String destination, String json) {
        if (!connected) {
            return false;
        }
        send(new StompFrame("SEND", Map.of("destination", destination, "content-type", "application/json"), json));
        return true;
    }

    public void close() {
        closed = true;
        reconnects.shutdownNow();
        WebSocket current = socket;
        if (current != null) {
            current.sendClose(WebSocket.NORMAL_CLOSURE, "bye");
        }
    }

    @Override
    public void onOpen(WebSocket webSocket) {
        socket = webSocket;
        // heart-beat 0,0: the server's simple broker does not send heart-beats either
        send(new StompFrame("CONNECT",
                Map.of("accept-version", "1.2", "heart-beat", "0,0", "Authorization", token), ""));
        webSocket.request(1);
    }

    @Override
    public CompletionStage<?> onText(WebSocket webSocket, CharSequence data, boolean last) {
        partialMessage.append(data);
        if (last) {
            String text = partialMessage.toString();
            partialMessage.setLength(0);
            StompFrame.parseAll(text).forEach(this::handle);
        }
        webSocket.request(1);
        return null;
    }

    @Override
    public CompletionStage<?> onClose(WebSocket webSocket, int statusCode, String reason) {
        connectionLost();
        return null;
    }

    @Override
    public void onError(WebSocket webSocket, Throwable error) {
        connectionLost();
    }

    private void handle(StompFrame frame) {
        switch (frame.command()) {
            case "CONNECTED" -> {
                connected = true;
                handler.onConnected();
            }
            case "MESSAGE" -> {
                Consumer<String> listener = subscriptions.get(frame.headers().get("subscription"));
                if (listener != null) {
                    listener.accept(frame.body());
                }
            }
            case "ERROR" -> {
                closed = true; // the server closes the socket after an ERROR frame; do not reconnect
                handler.onRefused(frame.headers().getOrDefault("message", frame.body()));
            }
            default -> { /* RECEIPT and others are not used */ }
        }
    }

    private void connectionLost() {
        connected = false;
        subscriptions.clear();
        if (!closed) {
            handler.onDisconnected();
            reconnects.schedule(this::connect, RECONNECT_SECONDS, TimeUnit.SECONDS);
        }
    }

    private synchronized void send(StompFrame frame) {
        WebSocket current = socket;
        if (current == null) {
            return;
        }
        String text = frame.encode();
        lastSend = lastSend.exceptionally(error -> null).thenCompose(previous -> current.sendText(text, true));
    }
}
