package cz.chatapp.backend.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record GuestRequest(
        @NotBlank(message = "Nickname is required")
        @Size(max = 30, message = "Nickname can have at most 30 characters")
        String nickname) {
}
