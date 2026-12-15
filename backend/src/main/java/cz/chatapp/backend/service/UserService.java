package cz.chatapp.backend.service;

import cz.chatapp.backend.config.RabbitMQConfig;
import cz.chatapp.backend.exception.UnauthorizedException;
import cz.chatapp.backend.exception.UsernameTakenException;
import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.ChatUserRepository;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.model.entity.ChatUser;
import lombok.AllArgsConstructor;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AllArgsConstructor
public class UserService {
    private final ChatUserRepository userRepository;
    private final ChatRoomRepository chatRoomRepository;

    private final RabbitMQConfig rabbitMQConfig;
    private final RabbitAdmin rabbitAdmin;

    private final PasswordEncoder passwordEncoder;
    private final SessionService sessionService;

    /**
     * Creates the user, joins them to the Public room and creates their message queue.
     * Transactional: if the queue cannot be created, the user is not saved either.
     */
    @Transactional
    public void registerUser(String username, String password) {
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            throw new UsernameTakenException(username);
        }
        ChatUser user = new ChatUser();
        user.setUsername(username);
        user.setPassword(passwordEncoder.encode(password));
        user.addRoom(chatRoomRepository.findByChatNameIgnoreCase("Public"));

        declareUserQueue(userRepository.save(user));
    }

    public UserToken login(String username, String password) {
        ChatUser user = userRepository.findChatUserByUsernameIgnoreCase(username);
        // the same message for both cases, so nobody can probe which usernames exist
        if (user == null || !passwordEncoder.matches(password, user.getPassword())) {
            throw new UnauthorizedException("Wrong username or password");
        }
        // users outlive RabbitMQ containers, so make sure the queue still exists
        declareUserQueue(user);
        return sessionService.start(user);
    }

    public void logout(String token) {
        sessionService.end(token);
    }

    // declaring is idempotent: an existing queue and its messages are kept
    private void declareUserQueue(ChatUser user) {
        Queue userQueue = rabbitMQConfig.createUserQueue(user.getUserId());
        rabbitAdmin.declareQueue(userQueue);
        rabbitAdmin.declareBinding(rabbitMQConfig.bindUserQueue(
                userQueue, rabbitMQConfig.chatroomExchange()
        ));
    }
}
