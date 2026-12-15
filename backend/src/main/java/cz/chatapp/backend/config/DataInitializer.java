package cz.chatapp.backend.config;

import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.entity.ChatRoom;
import lombok.AllArgsConstructor;
import org.springframework.boot.CommandLineRunner;
import org.springframework.stereotype.Component;

/** Creates the "Public" room on startup if the database does not have it yet. */
@Component
@AllArgsConstructor
public class DataInitializer implements CommandLineRunner {
    private final ChatRoomRepository chatRoomRepository;

    @Override
    public void run(String... args) {
        ChatRoom chatRoom = new ChatRoom();
        chatRoom.setChatName(ChatRoom.PUBLIC_ROOM_NAME);

        if (chatRoomRepository.existsByChatNameIgnoreCase(chatRoom.getChatName())) {
            System.out.println("Chat room 'Public' already exists");
        } else {
            chatRoomRepository.save(chatRoom);
            System.out.println("Chat room 'Public' created");
        }
    }
}
