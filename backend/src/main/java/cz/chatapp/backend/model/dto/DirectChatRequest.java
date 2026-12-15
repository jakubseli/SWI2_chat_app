package cz.chatapp.backend.model.dto;

import jakarta.validation.constraints.NotBlank;

/** Opens (or creates) the direct chat with this user. */
public record DirectChatRequest(@NotBlank(message = "Choose who to message") String username) {
}
