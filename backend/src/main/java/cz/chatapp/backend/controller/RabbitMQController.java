package cz.chatapp.backend.controller;

import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.service.MessageQueueService;
import lombok.AllArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@AllArgsConstructor
@RestController
public class RabbitMQController {
    private final MessageQueueService messageQueueService;

    /** Messages waiting in the logged-in user's queue; the token decides whose queue it is. */
    @GetMapping(value = "/api/queue")
    public List<PayloadMessage> getMessages(UserToken user) {
        return messageQueueService.pickup(user.getUserId());
    }
}
