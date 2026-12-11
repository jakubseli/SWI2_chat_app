package cz.chatapp.backend.model;

import cz.chatapp.backend.model.entity.ChatUser;
import org.springframework.data.repository.CrudRepository;

import java.util.UUID;

public interface ChatUserRepository extends CrudRepository<ChatUser, UUID> {
    ChatUser findChatUserByUsernameIgnoreCase(String username);
    boolean existsByUsernameIgnoreCase(String username);
}
