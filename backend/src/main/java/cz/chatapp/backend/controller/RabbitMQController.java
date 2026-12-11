package cz.chatapp.backend.controller;

import cz.chatapp.backend.model.dto.PayloadMessage;
import lombok.AllArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@AllArgsConstructor
@RestController
public class RabbitMQController {
    private RabbitAdmin rabbitAdmin;
    private RabbitTemplate rabbitTemplate;

    @GetMapping(value = "/api/queue")
    public List<PayloadMessage> getMessages(@RequestParam String userId) {
        List<PayloadMessage> receivedMessages = new ArrayList<>();
        String queueName = "chatroom.queue." + userId;
        while (Objects.requireNonNull(rabbitAdmin.getQueueInfo(queueName))
                .getMessageCount() != 0) {
            PayloadMessage foo = (PayloadMessage) rabbitTemplate.receiveAndConvert(queueName);
            System.out.println("Received message: " + foo.getContent());
            receivedMessages.add(foo);
        }
        return receivedMessages;
    }
}
