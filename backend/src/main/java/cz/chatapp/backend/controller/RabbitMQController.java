package cz.chatapp.backend.controller;

import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.service.ChatMessageService;
import cz.chatapp.backend.service.SessionService;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@AllArgsConstructor
@RestController
public class RabbitMQController {
    private final ChatMessageService chatMessageService;
    private final SessionService sessionService;

    /** Messages waiting in the logged-in user's queue; the token decides whose queue it is. */
    @GetMapping(value = "/api/queue")
    public List<PayloadMessage> getMessages(
            @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String token) {
        return chatMessageService.pickupMessages(sessionService.require(token).getUserId());
    }
}
