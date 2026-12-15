package cz.chatapp.backend.controller;

import cz.chatapp.backend.exception.ForbiddenException;
import cz.chatapp.backend.exception.NotFoundException;
import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.service.ChatMessageService;
import lombok.AllArgsConstructor;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import java.security.Principal;

/** Messages clients send over the WebSocket (STOMP). */
@AllArgsConstructor
@Controller
public class ChatController {
    private ChatMessageService chatMessageService;

    @MessageMapping("/message") // url: /app/message, body: {"roomId": 1, "content": "..."}
    public void receiveMessage(@Payload PayloadMessage message, Principal sender) {
        // the sender is whoever logged in on this connection (StompAuthInterceptor), not what the client wrote
        chatMessageService.send(sender.getName(), message.getRoomId(), message.getContent());
    }

    /** Tells only the sender why their message was refused; they subscribe to /user/queue/errors. */
    @MessageExceptionHandler({IllegalArgumentException.class, ForbiddenException.class, NotFoundException.class})
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public String handleRefusedMessage(RuntimeException e) {
        return e.getMessage();
    }
}
