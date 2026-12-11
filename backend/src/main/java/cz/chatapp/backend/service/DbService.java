package cz.chatapp.backend.service;

import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.ChatUserRepository;
import cz.chatapp.backend.model.entity.ChatRoom;
import cz.chatapp.backend.model.entity.ChatUser;
import cz.chatapp.backend.model.entity.Message;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;

@AllArgsConstructor
@Service
public class DbService {
    private final ChatUserRepository chatUserRepository;
    private final ChatRoomRepository chatRoomRepository;

    public ResponseEntity<List<ChatUser>> getAllUsers() {
        List<ChatUser> chatUsers = (List<ChatUser>) chatUserRepository.findAll();
        chatUsers.forEach(chatUser -> chatUser.setJoinedRooms(null));
        chatUsers.forEach(chatUser -> chatUser.setMessages(null));
        return ResponseEntity.ok(chatUsers);
    }

    public ResponseEntity<List<ChatRoom>> getAllRooms(String username) {
        List<ChatRoom> chatRooms = chatRoomRepository.findByJoinedUsers_Username(username);
        chatRooms.forEach(chatRoom -> chatRoom.setJoinedUsers(null));
        for (ChatRoom chatRoom : chatRooms) {
            for (Message message : chatRoom.getMessages()) {
                message.setChatRoom(null);
                message.getChatUser().setJoinedRooms(null);
                message.getChatUser().setMessages(null);
            }
        }
        return ResponseEntity.ok(chatRooms);
    }
}









