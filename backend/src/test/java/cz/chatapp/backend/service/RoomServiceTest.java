package cz.chatapp.backend.service;

import cz.chatapp.backend.exception.ConflictException;
import cz.chatapp.backend.exception.ForbiddenException;
import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.ChatUserRepository;
import cz.chatapp.backend.model.MessageRepository;
import cz.chatapp.backend.model.dto.ChatRoomDto;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.model.entity.ChatRoom;
import cz.chatapp.backend.model.entity.ChatUser;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RoomServiceTest {
    @Mock ChatRoomRepository chatRoomRepository;
    @Mock ChatUserRepository chatUserRepository;
    @Mock MessageRepository messageRepository;
    @Mock MessageQueueService messageQueueService;
    @InjectMocks RoomService service;

    private final ChatUser alice = user("alice");
    private final ChatUser bob = user("bob");
    private final ChatRoom publicRoom = room(1, ChatRoom.PUBLIC_ROOM_NAME);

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

    private static UserToken login(ChatUser user) {
        return new UserToken(user.getUserId(), user.getUsername(), "token", user.isGuest());
    }

    @BeforeEach
    void setUp() {
        lenient().when(chatUserRepository.findById(alice.getUserId())).thenReturn(Optional.of(alice));
        lenient().when(chatUserRepository.findChatUserByUsernameIgnoreCase("bob")).thenReturn(bob);
        lenient().when(chatRoomRepository.findById(1)).thenReturn(Optional.of(publicRoom));
        lenient().when(chatRoomRepository.save(any())).thenAnswer(call -> {
            ChatRoom saved = call.getArgument(0);
            saved.setRoomId(10);
            return saved;
        });
    }

    @Test
    void createdRoomHasTheCreatorAsMember() {
        ChatRoomDto room = service.createRoom(login(alice), "  Games ");

        assertThat(room.name()).isEqualTo("Games");
        assertThat(alice.getJoinedRooms()).extracting(ChatRoom::getRoomId).containsExactly(10);
        verify(messageQueueService).bindToRoom(alice.getUserId(), 10);
    }

    @Test
    void roomNamesAreUnique() {
        when(chatRoomRepository.existsByChatNameIgnoreCase("public")).thenReturn(true);
        assertThatThrownBy(() -> service.createRoom(login(alice), "public"))
                .isInstanceOf(ConflictException.class);
        verify(chatRoomRepository, never()).save(any());
    }

    @Test
    void guestsCannotCreateOrJoinRooms() {
        UserToken guest = new UserToken(UUID.randomUUID(), "visitor", "token", true);
        assertThatThrownBy(() -> service.createRoom(guest, "Mine")).isInstanceOf(ForbiddenException.class);
        assertThatThrownBy(() -> service.joinRoom(guest, 1)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void joiningTwiceAddsTheMemberOnce() {
        ChatRoom games = room(5, "Games");
        when(chatRoomRepository.findById(5)).thenReturn(Optional.of(games));

        service.joinRoom(login(alice), 5);
        service.joinRoom(login(alice), 5);

        assertThat(games.getJoinedUsers()).containsExactly(alice);
    }

    @Test
    void leavingRemovesMemberAndBinding() {
        ChatRoom games = room(5, "Games");
        alice.addRoom(games);
        when(chatRoomRepository.findById(5)).thenReturn(Optional.of(games));

        service.leaveRoom(login(alice), 5);

        assertThat(games.getJoinedUsers()).isEmpty();
        assertThat(alice.getJoinedRooms()).isEmpty();
        verify(messageQueueService).unbindFromRoom(alice.getUserId(), 5);
    }

    @Test
    void nobodyLeavesThePublicRoom() {
        assertThatThrownBy(() -> service.leaveRoom(login(alice), 1)).isInstanceOf(ForbiddenException.class);
    }

    @Test
    void directChatIsCreatedOnceAndNamedAfterTheOtherPerson() {
        ChatRoomDto created = service.openDirectChat(login(alice), "bob");

        assertThat(created.direct()).isTrue();
        assertThat(created.name()).isEqualTo("bob");
        verify(messageQueueService).bindToRoom(alice.getUserId(), 10);
        verify(messageQueueService).bindToRoom(bob.getUserId(), 10);

        ChatRoom existing = alice.getJoinedRooms().get(0);
        when(chatRoomRepository.findDirectRoom(alice.getUserId(), bob.getUserId())).thenReturn(Optional.of(existing));
        assertThat(service.openDirectChat(login(alice), "bob").roomId()).isEqualTo(10);
        verify(chatRoomRepository).save(any()); // only the first time
    }

    @Test
    void historyIsOnlyForMembersExceptInThePublicRoom() {
        ChatRoom secret = room(6, "Secret");
        when(chatRoomRepository.findById(6)).thenReturn(Optional.of(secret));

        assertThatThrownBy(() -> service.history(login(alice), 6)).isInstanceOf(ForbiddenException.class);
        UserToken guest = new UserToken(UUID.randomUUID(), "visitor", "token", true);
        assertThat(service.history(guest, 1)).isEmpty();
        verify(messageRepository, never()).findByChatRoom_RoomIdOrderBySendTimeAscMessageIdAsc(6);
    }

    @Test
    void cannotJoinSomeoneElsesDirectChat() {
        ChatRoom direct = room(7, null);
        direct.setDirect(true);
        when(chatRoomRepository.findById(7)).thenReturn(Optional.of(direct));
        assertThatThrownBy(() -> service.joinRoom(login(alice), 7)).isInstanceOf(ForbiddenException.class);
        verify(messageQueueService, never()).bindToRoom(any(), anyInt());
    }
}
