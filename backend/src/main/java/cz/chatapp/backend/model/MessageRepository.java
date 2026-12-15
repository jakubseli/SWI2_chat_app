package cz.chatapp.backend.model;

import cz.chatapp.backend.model.entity.Message;
import org.springframework.data.repository.CrudRepository;

import java.util.List;

public interface MessageRepository extends CrudRepository<Message, Integer> {
    List<Message> findByChatRoom_RoomIdOrderBySendTimeAscMessageIdAsc(Integer roomId);
}
