package cz.chatapp.backend.model.dto;

import cz.chatapp.backend.model.entity.ChatRoom;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreateRoomRequest(
        @NotBlank(message = "Room name is required")
        @Size(max = ChatRoom.MAX_NAME_LENGTH, message = "Room name can have at most 50 characters")
        String name) {
}
