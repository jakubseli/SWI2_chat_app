package cz.chatapp.backend.service;

import cz.chatapp.backend.config.RabbitMQConfig;
import cz.chatapp.backend.model.dto.PayloadMessage;
import lombok.AllArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

@AllArgsConstructor
@Service
public class ChatMessageService {
    private final RabbitTemplate rabbitTemplate;

    public void broadcastMessage(PayloadMessage message) {
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.CHATROOM_EXCHANGE, "", message);
    }
}
