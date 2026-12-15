package cz.chatapp.backend.model.dto;

import cz.chatapp.backend.model.entity.ChatRoom;

/** A room in the room list; its messages come from /chatrooms/{roomId}/messages. */
public record ChatRoomDto(Integer roomId, String chatName) {
    public static ChatRoomDto from(ChatRoom room) {
        return new ChatRoomDto(room.getRoomId(), room.getChatName());
    }
}
