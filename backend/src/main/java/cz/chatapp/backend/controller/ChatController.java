package cz.chatapp.backend.controller;

import cz.chatapp.backend.exception.UnauthorizedException;
import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.service.ChatMessageService;
import lombok.AllArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;

@AllArgsConstructor
@Controller
public class ChatController {
    private SimpMessagingTemplate messagingTemplate;
    private ChatMessageService chatMessageService;

    @MessageMapping("/message") // url: /app/message
    public void receivePublicMessage(@Payload PayloadMessage message, Principal sender) {
        // the sender is whoever logged in on this connection, not what the client wrote
        message.setSenderName(requireLoggedIn(sender));

        // saved first, so an invalid message is never delivered to anyone
        PayloadMessage saved = chatMessageService.saveMessage(message);

        // odešle zprávu do queue všech uživatelů
        chatMessageService.broadcastMessage(saved);

        // pošle zprávu přes websockety všem přihlášeným userům subscribnutých na /chatroom/1
        String destination = "/chatroom/" + saved.getReceiverChatRoomId();
        messagingTemplate.convertAndSend(destination, saved);
    }

    @MessageMapping("/private-message") // receiver subscribes to /user/queue/private
    public void receivePrivateMessage(@Payload PayloadMessage message, Principal sender) {
        message.setSenderName(requireLoggedIn(sender));
        messagingTemplate.convertAndSendToUser(
                message.getReceiverName(), "/queue/private", message);
    }

    /** Tells only the sender why their message was refused; they subscribe to /user/queue/errors. */
    @MessageExceptionHandler({IllegalArgumentException.class, UnauthorizedException.class})
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public String handleRefusedMessage(RuntimeException e) {
        return e.getMessage();
    }

    private static String requireLoggedIn(Principal sender) {
        if (sender == null) {
            throw new UnauthorizedException("Log in to send messages");
        }
        return sender.getName();
    }
}
