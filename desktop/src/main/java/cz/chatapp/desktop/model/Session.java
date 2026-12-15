package cz.chatapp.desktop.model;

import java.util.UUID;

/** What login returns; the token goes into the Authorization header and the STOMP CONNECT frame. */
public record Session(UUID userId, String username, String token, boolean guest) {
}
