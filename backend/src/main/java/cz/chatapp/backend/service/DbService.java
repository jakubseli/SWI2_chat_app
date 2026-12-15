package cz.chatapp.backend.service;

import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.ChatUserRepository;
import cz.chatapp.backend.model.MessageRepository;
import cz.chatapp.backend.model.dto.ChatRoomDto;
import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.model.dto.UserDto;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@AllArgsConstructor
@Service
public class DbService {
    private final ChatUserRepository chatUserRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final MessageRepository messageRepository;

    public List<UserDto> getAllUsers() {
        return chatUserRepository.findAll().stream()
                .map(UserDto::from)
                .toList();
    }

    public List<ChatRoomDto> getAllRooms(String username) {
        return chatRoomRepository.findByJoinedUsers_Username(username).stream()
                .map(ChatRoomDto::from)
                .toList();
    }

    // shortcut: returns the whole history, add paging when rooms get thousands of messages
    public List<PayloadMessage> getRoomMessages(Integer roomId) {
        return messageRepository.findByChatRoom_RoomIdOrderBySendTimeAscMessageIdAsc(roomId).stream()
                .map(PayloadMessage::from)
                .toList();
    }
}
