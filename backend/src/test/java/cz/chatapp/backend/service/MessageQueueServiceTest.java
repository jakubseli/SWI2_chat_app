package cz.chatapp.backend.service;

import cz.chatapp.backend.config.RabbitMQConfig;
import cz.chatapp.backend.model.dto.PayloadMessage;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MessageQueueServiceTest {
    @Mock RabbitTemplate rabbitTemplate;
    @Mock RabbitAdmin rabbitAdmin;
    @InjectMocks MessageQueueService service;

    private final UUID userId = UUID.randomUUID();
    private final String queue = "chatroom.queue." + userId;

    private static PayloadMessage message(int roomId, String content) {
        PayloadMessage message = new PayloadMessage();
        message.setRoomId(roomId);
        message.setContent(content);
        return message;
    }

    @Test
    void bindingConnectsTheUsersQueueToTheRoom() {
        service.bindToRoom(userId, 7);

        verify(rabbitAdmin).declareQueue(any());
        ArgumentCaptor<Binding> binding = ArgumentCaptor.forClass(Binding.class);
        verify(rabbitAdmin).declareBinding(binding.capture());
        assertThat(binding.getValue().getDestination()).isEqualTo(queue);
        assertThat(binding.getValue().getExchange()).isEqualTo(RabbitMQConfig.CHAT_EXCHANGE);
        assertThat(binding.getValue().getRoutingKey()).isEqualTo("room.7");
    }

    @Test
    void publishUsesTheRoomAsRoutingKey() {
        PayloadMessage message = message(7, "hi");
        service.publish(message);
        verify(rabbitTemplate).convertAndSend(RabbitMQConfig.CHAT_EXCHANGE, "room.7", message);
    }

    @Test
    void pickupReturnsNothingWhenThereIsNoQueue() {
        when(rabbitAdmin.getQueueInfo(anyString())).thenReturn(null);
        assertThat(service.pickup(userId)).isEmpty();
        verify(rabbitTemplate, never()).receiveAndConvert(anyString());
    }

    @Test
    void pickupTakesEveryWaitingMessage() {
        PayloadMessage first = message(1, "first");
        PayloadMessage second = message(1, "second");
        when(rabbitAdmin.getQueueInfo(queue)).thenReturn(new QueueInformation(queue, 2, 0));
        when(rabbitTemplate.receiveAndConvert(queue)).thenReturn(first, second, null);

        assertThat(service.pickup(userId)).containsExactly(first, second);
    }
}
