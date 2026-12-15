package cz.chatapp.backend.model;

import cz.chatapp.backend.model.entity.ChatRoom;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.ListCrudRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ChatRoomRepository extends ListCrudRepository<ChatRoom, Integer> {
    List<ChatRoom> findByJoinedUsers_UserId(UUID userId);
    List<ChatRoom> findByDirectFalseOrderByChatNameAsc();
    boolean existsByChatNameIgnoreCase(String chatName);
    ChatRoom findByChatNameIgnoreCase(String chatName);

    @Query("""
            select r from ChatRoom r join r.joinedUsers a join r.joinedUsers b
            where r.direct = true and a.userId = :userA and b.userId = :userB""")
    Optional<ChatRoom> findDirectRoom(UUID userA, UUID userB);
}
