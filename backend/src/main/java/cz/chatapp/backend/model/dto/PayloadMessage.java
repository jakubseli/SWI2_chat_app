package cz.chatapp.backend.model.dto;

import cz.chatapp.backend.model.entity.Message;
import lombok.Data;

@Data
public class PayloadMessage {
    private Integer messageId; // null until saved; lets clients drop duplicates
    private String senderName;
    private String receiverName;
    private String receiverChatRoomId;
    private String content;
    private String date;

    public static PayloadMessage from(Message message) {
        PayloadMessage payload = new PayloadMessage();
        payload.setMessageId(message.getMessageId());
        payload.setSenderName(message.getChatUser().getUsername());
        payload.setReceiverChatRoomId(message.getChatRoom().getRoomId().toString());
        payload.setContent(message.getContent());
        payload.setDate(message.getSendTime().toInstant().toString());
        return payload;
    }
}
