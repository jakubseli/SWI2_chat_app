package cz.chatapp.backend.controller;

import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.service.ChatMessageService;
import lombok.AllArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Controller;

@AllArgsConstructor
@Controller
public class ChatController {
    private SimpMessagingTemplate messagingTemplate;
    private ChatMessageService chatMessageService;

    @MessageMapping("/message") // url: /app/message
    public PayloadMessage receivePublicMessage(@Payload PayloadMessage message) {
        // saved first, so an invalid message is never delivered to anyone
        PayloadMessage saved = chatMessageService.saveMessage(message);

        // odešle zprávu do queue všech uživatelů
        chatMessageService.broadcastMessage(saved);

        // pošle zprávu přes websockety všem přihlášeným userům subscribnutých na /chatroom/1
        String destination = "/chatroom/" + saved.getReceiverChatRoomId();
        messagingTemplate.convertAndSend(destination, saved);
        return saved;
    }

    @MessageMapping("/private-message") // url: /user/username/private
    public PayloadMessage receivePrivateMessage(@Payload PayloadMessage message) {
        messagingTemplate.convertAndSendToUser(
                message.getReceiverName(), "/private", message);
        return message;
    }
}
