package cz.chatapp.backend.service;

import cz.chatapp.backend.exception.UnauthorizedException;
import cz.chatapp.backend.exception.UsernameTakenException;
import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.ChatUserRepository;
import cz.chatapp.backend.model.dto.UserDto;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.model.entity.ChatRoom;
import cz.chatapp.backend.model.entity.ChatUser;
import lombok.AllArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
@AllArgsConstructor
public class UserService {
    private final ChatUserRepository userRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final MessageQueueService messageQueueService;
    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;

    /**
     * Creates the user, joins them to the Public room and creates their message queue.
     * Transactional: if the queue cannot be created, the user is not saved either.
     */
    @Transactional
    public void registerUser(String username, String password) {
        String name = username.trim();
        if (userRepository.existsByUsernameIgnoreCase(name)) {
            throw new UsernameTakenException(name);
        }
        ChatRoom publicRoom = chatRoomRepository.findByChatNameIgnoreCase(ChatRoom.PUBLIC_ROOM_NAME);
        ChatUser user = new ChatUser();
        user.setUsername(name);
        user.setPassword(passwordEncoder.encode(password));
        user.addRoom(publicRoom);

        ChatUser saved = userRepository.save(user);
        messageQueueService.bindToRoom(saved.getUserId(), publicRoom.getRoomId());
    }

    public UserToken login(String username, String password) {
        ChatUser user = userRepository.findChatUserByUsernameIgnoreCase(username);
        // the same message for every case, so nobody can probe which usernames exist
        if (user == null || user.isGuest() || !passwordEncoder.matches(password, user.getPassword())) {
            throw new UnauthorizedException("Wrong username or password");
        }
        // users outlive RabbitMQ containers, so make sure the queue and its bindings still exist
        chatRoomRepository.findByJoinedUsers_UserId(user.getUserId())
                .forEach(room -> messageQueueService.bindToRoom(user.getUserId(), room.getRoomId()));
        return sessionService.start(user);
    }

    /**
     * A guest picks a nickname and chats in the Public room without an account.
     * Guests have no queue: they read Public messages straight from the WebSocket.
     */
    @Transactional
    public UserToken loginAsGuest(String nickname) {
        String name = nickname.trim();
        ChatUser guest = userRepository.findChatUserByUsernameIgnoreCase(name);
        if (guest == null) {
            guest = new ChatUser();
            guest.setUsername(name);
            guest.setGuest(true);
            // nobody knows this password, so a guest name can never be used to log in
            guest.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
            guest = userRepository.save(guest);
        } else if (!guest.isGuest()) {
            throw new UsernameTakenException(name);
        }
        // shortcut: a guest name is not protected, two guests who type the same name share it; fine for a public room
        return sessionService.start(guest);
    }

    public void logout(String token) {
        sessionService.end(token);
    }

    /** Registered users, to start a direct chat with. */
    public List<UserDto> registeredUsers() {
        return userRepository.findByGuestFalseOrderByUsernameAsc().stream()
                .map(UserDto::from)
                .toList();
    }
}
