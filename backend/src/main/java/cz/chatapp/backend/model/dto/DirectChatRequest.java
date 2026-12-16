package cz.chatapp.backend.model.dto;

import jakarta.validation.constraints.NotBlank;

public record DirectChatRequest(@NotBlank(message = "Choose who to message") String username) {
}
