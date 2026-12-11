package cz.chatapp.backend.model;

import cz.chatapp.backend.model.entity.Message;
import org.springframework.data.repository.CrudRepository;

public interface MessageRepository extends CrudRepository<Message, Integer> {

}
