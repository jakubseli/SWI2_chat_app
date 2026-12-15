package cz.chatapp.backend.service;

import cz.chatapp.backend.config.RabbitMQConfig;
import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.ChatUserRepository;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.model.entity.ChatUser;
import lombok.AllArgsConstructor;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.rabbit.core.RabbitAdmin;
import org.springframework.stereotype.Service;

@Service
@AllArgsConstructor
public class UserService {
    private final ChatUserRepository userRepository;
    private final ChatRoomRepository chatRoomRepository;

    private final RabbitMQConfig rabbitMQConfig;
    private final RabbitAdmin rabbitAdmin;

    public String registerUser(String username, String password) {
        String ret;
        if (userRepository.existsByUsernameIgnoreCase(username)) {
            ret = "Username already taken!";
        } else {
            ChatUser user = new ChatUser();
            user.setUsername(username);
            // Tady by bylo šifrování hesla (BCrypt, add salt)
            user.setPassword(password);

            user.addRoom(chatRoomRepository.findByChatNameIgnoreCase("Public"));

            ChatUser savedUser = userRepository.save(user);
            declareUserQueue(savedUser);

            ret = "User registered successfully!";
        }
        return ret;
    }

    public UserToken login(String username, String password) {
        ChatUser user = userRepository.findChatUserByUsernameIgnoreCase(username);
        if (user != null) {
            if (user.getPassword().equals(password)) {
                // users outlive RabbitMQ containers, so make sure the queue still exists
                declareUserQueue(user);
                return new UserToken(user.getUserId(), user.getUsername());
            } else {
                throw new RuntimeException("Wrong password!");
            }
        } else {
            throw new IllegalArgumentException("Username does not exist!");
        }
    }

    // declaring is idempotent: an existing queue and its messages are kept
    private void declareUserQueue(ChatUser user) {
        Queue userQueue = rabbitMQConfig.createUserQueue(user.getUserId().toString());
        rabbitAdmin.declareQueue(userQueue);
        rabbitAdmin.declareBinding(rabbitMQConfig.bindUserQueue(
                userQueue, rabbitMQConfig.chatroomExchange()
        ));
    }
}
