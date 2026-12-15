package cz.chatapp.desktop.model;

import java.time.Instant;

public record ChatMessage(Integer messageId, Integer roomId, String senderName, boolean senderGuest,
                          String content, String date) {
    public static final int MAX_LENGTH = 2000; // same as Message.MAX_CONTENT_LENGTH on the server

    public Instant time() {
        return Instant.parse(date);
    }
}
