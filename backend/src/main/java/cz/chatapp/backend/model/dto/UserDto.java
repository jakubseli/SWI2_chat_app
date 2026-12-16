package cz.chatapp.backend.model.dto;

import cz.chatapp.backend.model.entity.ChatUser;

import java.util.UUID;

public record UserDto(UUID userId, String username) {
    public static UserDto from(ChatUser user) {
        return new UserDto(user.getUserId(), user.getUsername());
    }
}
