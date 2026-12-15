package cz.chatapp.backend.service;

import cz.chatapp.backend.model.dto.PayloadMessage;
import lombok.AllArgsConstructor;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static cz.chatapp.backend.config.RabbitMQConfig.CHAT_EXCHANGE;
import static cz.chatapp.backend.config.RabbitMQConfig.roomRoutingKey;
import static cz.chatapp.backend.config.RabbitMQConfig.userQueueName;

/** Delivers messages through RabbitMQ: one queue per user, bound to each room the user is in. */
@AllArgsConstructor
@Service
public class MessageQueueService {
    private final RabbitTemplate rabbitTemplate;
    private final RabbitAdmin rabbitAdmin;

    /** Makes sure the user's queue gets the room's messages. Safe to call again: nothing is lost. */
    public void bindToRoom(UUID userId, Integer roomId) {
        // durable: RabbitMQ 4 rejects transient non-exclusive queues
        rabbitAdmin.declareQueue(new Queue(userQueueName(userId), true));
        rabbitAdmin.declareBinding(binding(userId, roomId));
    }

    public void unbindFromRoom(UUID userId, Integer roomId) {
        rabbitAdmin.removeBinding(binding(userId, roomId));
    }

    /** Puts a saved message into the queue of every member of its room. */
    public void publish(PayloadMessage message) {
        rabbitTemplate.convertAndSend(CHAT_EXCHANGE, roomRoutingKey(message.getRoomId()), message);
    }

    /** Takes every message waiting in the user's queue. Each message is returned only once. */
    public List<PayloadMessage> pickup(UUID userId) {
        String queueName = userQueueName(userId);
        List<PayloadMessage> messages = new ArrayList<>();
        // guests have no queue, and it is gone if RabbitMQ was reset since login (logging in recreates it)
        if (rabbitAdmin.getQueueInfo(queueName) == null) {
            return messages;
        }
        Object message;
        while ((message = rabbitTemplate.receiveAndConvert(queueName)) != null) {
            messages.add((PayloadMessage) message);
        }
        return messages;
    }

    private static Binding binding(UUID userId, Integer roomId) {
        return new Binding(userQueueName(userId), Binding.DestinationType.QUEUE,
                CHAT_EXCHANGE, roomRoutingKey(roomId), null);
    }
}
