package cz.chatapp.backend.service;

import cz.chatapp.backend.exception.UnauthorizedException;
import cz.chatapp.backend.exception.UsernameTakenException;
import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.ChatUserRepository;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.model.entity.ChatRoom;
import cz.chatapp.backend.model.entity.ChatUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {
    @Mock ChatUserRepository userRepository;
    @Mock ChatRoomRepository chatRoomRepository;
    @Mock MessageQueueService messageQueueService;

    private final PasswordEncoder encoder = new BCryptPasswordEncoder(4); // low cost keeps the test fast
    private final SessionService sessions = new SessionService();
    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(userRepository, chatRoomRepository, messageQueueService, encoder, sessions);
    }

    private ChatUser existingUser(String username, String password) {
        ChatUser user = new ChatUser();
        user.setUserId(UUID.randomUUID());
        user.setUsername(username);
        user.setPassword(encoder.encode(password));
        when(userRepository.findChatUserByUsernameIgnoreCase(username)).thenReturn(user);
        return user;
    }

    @Test
    void registerStoresHashedPasswordJoinsPublicAndCreatesQueue() {
        ChatRoom publicRoom = new ChatRoom();
        publicRoom.setRoomId(1);
        when(chatRoomRepository.findByChatNameIgnoreCase("Public")).thenReturn(publicRoom);
        when(userRepository.save(any())).thenAnswer(call -> {
            ChatUser user = call.getArgument(0);
            user.setUserId(UUID.randomUUID());
            return user;
        });

        service.registerUser("alice", "secret");

        ArgumentCaptor<ChatUser> saved = ArgumentCaptor.forClass(ChatUser.class);
        verify(userRepository).save(saved.capture());
        assertThat(saved.getValue().getPassword()).isNotEqualTo("secret");
        assertThat(encoder.matches("secret", saved.getValue().getPassword())).isTrue();
        assertThat(saved.getValue().getJoinedRooms()).hasSize(1);
        verify(messageQueueService).bindToRoom(saved.getValue().getUserId(), 1);
    }

    @Test
    void registerRefusesTakenUsername() {
        when(userRepository.existsByUsernameIgnoreCase("alice")).thenReturn(true);
        assertThatThrownBy(() -> service.registerUser("alice", "secret"))
                .isInstanceOf(UsernameTakenException.class);
        verify(userRepository, never()).save(any());
    }

    @Test
    void loginStartsSessionForTheUser() {
        ChatUser alice = existingUser("alice", "secret");
        ChatRoom publicRoom = new ChatRoom();
        publicRoom.setRoomId(1);
        when(chatRoomRepository.findByJoinedUsers_UserId(alice.getUserId())).thenReturn(List.of(publicRoom));

        UserToken login = service.login("alice", "secret");

        assertThat(login.getUserId()).isEqualTo(alice.getUserId());
        assertThat(login.getToken()).isNotBlank();
        assertThat(sessions.find(login.getToken())).map(UserToken::getUsername).contains("alice");
        assertThat(login.isGuest()).isFalse();
        verify(messageQueueService).bindToRoom(alice.getUserId(), 1); // in case RabbitMQ was reset
    }

    @Test
    void loginRefusesWrongPasswordAndUnknownUserWithTheSameMessage() {
        existingUser("alice", "secret");

        assertThatThrownBy(() -> service.login("alice", "wrong"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Wrong username or password");
        assertThatThrownBy(() -> service.login("nobody", "secret"))
                .isInstanceOf(UnauthorizedException.class)
                .hasMessage("Wrong username or password");
    }

    @Test
    void logoutEndsTheSession() {
        existingUser("alice", "secret");
        String token = service.login("alice", "secret").getToken();

        service.logout(token);

        assertThat(sessions.find(token)).isEmpty();
    }

    @Test
    void guestGetsASessionButNoQueue() {
        when(userRepository.save(any())).thenAnswer(call -> {
            ChatUser user = call.getArgument(0);
            user.setUserId(UUID.randomUUID());
            return user;
        });

        UserToken guest = service.loginAsGuest(" visitor ");

        assertThat(guest.isGuest()).isTrue();
        assertThat(guest.getUsername()).isEqualTo("visitor");
        assertThat(sessions.find(guest.getToken())).isPresent();
        verify(messageQueueService, never()).bindToRoom(any(), any());
    }

    @Test
    void guestCannotTakeARegisteredName() {
        existingUser("alice", "secret");
        assertThatThrownBy(() -> service.loginAsGuest("alice")).isInstanceOf(UsernameTakenException.class);
    }

    @Test
    void guestNameCannotBeUsedToLogIn() {
        ChatUser guest = existingUser("visitor", "whatever");
        guest.setGuest(true);
        assertThatThrownBy(() -> service.login("visitor", "whatever")).isInstanceOf(UnauthorizedException.class);
    }
}
