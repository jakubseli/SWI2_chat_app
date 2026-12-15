package cz.chatapp.backend.model.dto;

import cz.chatapp.backend.model.entity.Message;
import lombok.Data;

/** A chat message as clients send it (roomId, content) and receive it (all fields). */
@Data
public class PayloadMessage {
    private Integer messageId; // null until saved; lets clients drop duplicates
    private Integer roomId;
    private String senderName;
    private boolean senderGuest;
    private String content;
    private String date; // ISO-8601, always the server's time

    public static PayloadMessage from(Message message) {
        PayloadMessage payload = new PayloadMessage();
        payload.setMessageId(message.getMessageId());
        payload.setRoomId(message.getChatRoom().getRoomId());
        payload.setSenderName(message.getChatUser().getUsername());
        payload.setSenderGuest(message.getChatUser().isGuest());
        payload.setContent(message.getContent());
        payload.setDate(message.getSendTime().toInstant().toString());
        return payload;
    }
}
