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
        // odešle zprávu do queue všech uživatelů
        chatMessageService.broadcastMessage(message);

        // todo: práce s databází

        // pošle zprávu přes websockety všem přihlášeným userům subscribnutých na /chatroom/1
        String destination = "/chatroom/" + message.getReceiverChatRoomId();
        messagingTemplate.convertAndSend(destination, message);
        return message;
    }

    @MessageMapping("/private-message") // url: /user/username/private
    public PayloadMessage receivePrivateMessage(@Payload PayloadMessage message) {
        messagingTemplate.convertAndSendToUser(
                message.getReceiverName(), "/private", message);
        return message;
    }
}
