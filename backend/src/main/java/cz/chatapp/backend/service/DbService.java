package cz.chatapp.backend.service;

import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.ChatUserRepository;
import cz.chatapp.backend.model.MessageRepository;
import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.model.entity.ChatRoom;
import cz.chatapp.backend.model.entity.ChatUser;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;

import java.util.List;

@AllArgsConstructor
@Service
public class DbService {
    private final ChatUserRepository chatUserRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final MessageRepository messageRepository;

    public ResponseEntity<List<ChatUser>> getAllUsers() {
        List<ChatUser> chatUsers = (List<ChatUser>) chatUserRepository.findAll();
        chatUsers.forEach(chatUser -> chatUser.setJoinedRooms(null));
        chatUsers.forEach(chatUser -> chatUser.setMessages(null));
        return ResponseEntity.ok(chatUsers);
    }

    public ResponseEntity<List<ChatRoom>> getAllRooms(String username) {
        List<ChatRoom> chatRooms = chatRoomRepository.findByJoinedUsers_Username(username);
        chatRooms.forEach(chatRoom -> chatRoom.setJoinedUsers(null));
        // history comes from getRoomMessages, so the room list stays small
        chatRooms.forEach(chatRoom -> chatRoom.setMessages(null));
        return ResponseEntity.ok(chatRooms);
    }

    // shortcut: returns the whole history, add paging when rooms get thousands of messages
    public List<PayloadMessage> getRoomMessages(Integer roomId) {
        return messageRepository.findByChatRoom_RoomIdOrderBySendTimeAscMessageIdAsc(roomId).stream()
                .map(PayloadMessage::from)
                .toList();
    }
}
