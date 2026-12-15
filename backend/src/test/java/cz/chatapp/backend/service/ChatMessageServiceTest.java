package cz.chatapp.backend.service;

import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.ChatUserRepository;
import cz.chatapp.backend.model.MessageRepository;
import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.model.entity.ChatRoom;
import cz.chatapp.backend.model.entity.ChatUser;
import cz.chatapp.backend.model.entity.Message;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.amqp.core.QueueInformation;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.amqp.rabbit.core.RabbitTemplate;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class ChatMessageServiceTest {
    @Mock RabbitTemplate rabbitTemplate;
    @Mock RabbitAdmin rabbitAdmin;
    @Mock ChatUserRepository chatUserRepository;
    @Mock ChatRoomRepository chatRoomRepository;
    @Mock MessageRepository messageRepository;
    @InjectMocks ChatMessageService service;

    private final ChatUser alice = new ChatUser();
    private final ChatRoom publicRoom = new ChatRoom();

    @BeforeEach
    void setUp() {
        alice.setUsername("alice");
        publicRoom.setRoomId(1);
        lenient().when(chatUserRepository.findChatUserByUsernameIgnoreCase("alice")).thenReturn(alice);
        lenient().when(chatRoomRepository.findById(1)).thenReturn(Optional.of(publicRoom));
        lenient().when(messageRepository.save(any())).thenAnswer(call -> {
            Message saved = call.getArgument(0);
            saved.setMessageId(42);
            return saved;
        });
    }

    private static PayloadMessage payload(String sender, String roomId, String content) {
        PayloadMessage payload = new PayloadMessage();
        payload.setSenderName(sender);
        payload.setReceiverChatRoomId(roomId);
        payload.setContent(content);
        payload.setDate("1999-01-01T00:00:00Z"); // a client's clock must not be trusted
        return payload;
    }

    @Test
    void savesMessageAndReturnsItWithIdAndServerTime() {
        PayloadMessage saved = service.saveMessage(payload("alice", "1", "hello"));

        assertThat(saved.getMessageId()).isEqualTo(42);
        assertThat(saved.getSenderName()).isEqualTo("alice");
        assertThat(saved.getReceiverChatRoomId()).isEqualTo("1");
        assertThat(saved.getContent()).isEqualTo("hello");
        assertThat(saved.getDate()).doesNotStartWith("1999");
        verify(messageRepository).save(any());
    }

    @Test
    void rejectsBlankMessage() {
        assertThatThrownBy(() -> service.saveMessage(payload("alice", "1", "   ")))
                .isInstanceOf(IllegalArgumentException.class);
        verify(messageRepository, never()).save(any());
    }

    @Test
    void rejectsTooLongMessage() {
        String tooLong = "x".repeat(Message.MAX_CONTENT_LENGTH + 1);
        assertThatThrownBy(() -> service.saveMessage(payload("alice", "1", tooLong)))
                .isInstanceOf(IllegalArgumentException.class);
        verify(messageRepository, never()).save(any());
    }

    @Test
    void rejectsUnknownSender() {
        assertThatThrownBy(() -> service.saveMessage(payload("mallory", "1", "hi")))
                .isInstanceOf(IllegalArgumentException.class);
        verify(messageRepository, never()).save(any());
    }

    @Test
    void rejectsUnknownOrInvalidRoom() {
        when(chatRoomRepository.findById(99)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.saveMessage(payload("alice", "99", "hi")))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.saveMessage(payload("alice", "abc", "hi")))
                .isInstanceOf(IllegalArgumentException.class);
        verify(messageRepository, never()).save(any());
    }

    @Test
    void pickupReturnsNothingWhenQueueIsGone() {
        when(rabbitAdmin.getQueueInfo(anyString())).thenReturn(null);
        assertThat(service.pickupMessages(UUID.randomUUID())).isEmpty();
        verify(rabbitTemplate, never()).receiveAndConvert(anyString());
    }

    @Test
    void pickupTakesEveryWaitingMessage() {
        UUID userId = UUID.randomUUID();
        String queue = "chatroom.queue." + userId;
        PayloadMessage first = payload("alice", "1", "first");
        PayloadMessage second = payload("alice", "1", "second");
        when(rabbitAdmin.getQueueInfo(queue)).thenReturn(new QueueInformation(queue, 2, 0));
        when(rabbitTemplate.receiveAndConvert(queue)).thenReturn(first, second, null);

        assertThat(service.pickupMessages(userId)).containsExactly(first, second);
    }
}
