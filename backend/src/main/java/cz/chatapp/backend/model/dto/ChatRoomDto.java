package cz.chatapp.backend.model.dto;

import cz.chatapp.backend.model.entity.ChatRoom;

import java.util.UUID;

/** A chat as one user sees it; its messages come from /api/rooms/{roomId}/messages. */
public record ChatRoomDto(Integer roomId, String name, boolean direct) {
    public static ChatRoomDto from(ChatRoom room, UUID viewerId) {
        return new ChatRoomDto(room.getRoomId(), room.displayNameFor(viewerId), room.isDirect());
    }
}
