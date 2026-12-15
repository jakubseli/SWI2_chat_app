package cz.chatapp.backend.service;

import cz.chatapp.backend.exception.ForbiddenException;
import cz.chatapp.backend.exception.NotFoundException;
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
import org.springframework.messaging.simp.SimpMessagingTemplate;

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
    @Mock ChatUserRepository chatUserRepository;
    @Mock ChatRoomRepository chatRoomRepository;
    @Mock MessageRepository messageRepository;
    @Mock MessageQueueService messageQueueService;
    @Mock SimpMessagingTemplate messagingTemplate;
    @InjectMocks ChatMessageService service;

    private final ChatUser alice = user("alice");
    private final ChatUser bob = user("bob");
    private final ChatRoom publicRoom = room(1, ChatRoom.PUBLIC_ROOM_NAME);
    private final ChatRoom bobsRoom = room(2, "Bob's room");

    private static ChatUser user(String name) {
        ChatUser user = new ChatUser();
        user.setUserId(UUID.randomUUID());
        user.setUsername(name);
        return user;
    }

    private static ChatRoom room(int id, String name) {
        ChatRoom room = new ChatRoom();
        room.setRoomId(id);
        room.setChatName(name);
        return room;
    }

    @BeforeEach
    void setUp() {
        bob.addRoom(bobsRoom);
        lenient().when(chatUserRepository.findChatUserByUsernameIgnoreCase("alice")).thenReturn(alice);
        lenient().when(chatUserRepository.findChatUserByUsernameIgnoreCase("bob")).thenReturn(bob);
        lenient().when(chatRoomRepository.findById(1)).thenReturn(Optional.of(publicRoom));
        lenient().when(chatRoomRepository.findById(2)).thenReturn(Optional.of(bobsRoom));
        lenient().when(messageRepository.save(any())).thenAnswer(call -> {
            Message saved = call.getArgument(0);
            saved.setMessageId(42);
            return saved;
        });
    }

    @Test
    void savesMessageWithIdAndServerTime() {
        PayloadMessage saved = service.send("alice", 1, "hello");

        assertThat(saved.getMessageId()).isEqualTo(42);
        assertThat(saved.getSenderName()).isEqualTo("alice");
        assertThat(saved.getRoomId()).isEqualTo(1);
        assertThat(saved.getContent()).isEqualTo("hello");
        assertThat(saved.getDate()).isNotBlank();
    }

    @Test
    void publicMessageGoesToTheQueuesAndThePublicTopic() {
        PayloadMessage saved = service.send("alice", 1, "hello");

        verify(messageQueueService).publish(saved);
        verify(messagingTemplate).convertAndSend(ChatMessageService.PUBLIC_ROOM_TOPIC, saved);
    }

    @Test
    void roomMessageNotifiesOnlyTheMembers() {
        service.send("bob", 2, "hi room");

        verify(messagingTemplate).convertAndSendToUser("bob", ChatMessageService.NOTIFY_QUEUE, 2);
        verify(messagingTemplate, never()).convertAndSendToUser(
                org.mockito.ArgumentMatchers.eq("alice"), anyString(), any());
        verify(messagingTemplate, never()).convertAndSend(anyString(), any(Object.class));
    }

    @Test
    void refusesNonMember() {
        assertThatThrownBy(() -> service.send("alice", 2, "let me in"))
                .isInstanceOf(ForbiddenException.class);
        verify(messageRepository, never()).save(any());
        verify(messageQueueService, never()).publish(any());
    }

    @Test
    void rejectsBlankAndTooLongMessages() {
        String tooLong = "x".repeat(Message.MAX_CONTENT_LENGTH + 1);
        assertThatThrownBy(() -> service.send("alice", 1, "   ")).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.send("alice", 1, tooLong)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> service.send("alice", 1, null)).isInstanceOf(IllegalArgumentException.class);
        verify(messageRepository, never()).save(any());
    }

    @Test
    void rejectsUnknownSender() {
        assertThatThrownBy(() -> service.send("mallory", 1, "hi"))
                .isInstanceOf(IllegalArgumentException.class);
        verify(messageRepository, never()).save(any());
    }

    @Test
    void rejectsMissingOrUnknownRoom() {
        when(chatRoomRepository.findById(99)).thenReturn(Optional.empty());
        assertThatThrownBy(() -> service.send("alice", 99, "hi")).isInstanceOf(NotFoundException.class);
        assertThatThrownBy(() -> service.send("alice", null, "hi")).isInstanceOf(IllegalArgumentException.class);
        verify(messageRepository, never()).save(any());
    }
}
