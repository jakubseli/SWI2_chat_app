package cz.chatapp.desktop.model;

import java.util.UUID;

public record Session(UUID userId, String username, String token, boolean guest) {
}
