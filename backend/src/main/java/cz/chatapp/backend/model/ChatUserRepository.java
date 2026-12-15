package cz.chatapp.backend.model;

import cz.chatapp.backend.model.entity.ChatUser;
import org.springframework.data.repository.ListCrudRepository;

import java.util.List;
import java.util.UUID;

public interface ChatUserRepository extends ListCrudRepository<ChatUser, UUID> {
    ChatUser findChatUserByUsernameIgnoreCase(String username);
    boolean existsByUsernameIgnoreCase(String username);
    List<ChatUser> findByGuestFalseOrderByUsernameAsc();
}
