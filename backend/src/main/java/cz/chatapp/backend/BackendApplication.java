package cz.chatapp.backend;

import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.entity.ChatRoom;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
public class BackendApplication implements CommandLineRunner {

	@Autowired
	private ChatRoomRepository chatRoomRepository;

	public static void main(String[] args) {
		SpringApplication.run(BackendApplication.class, args);
	}

	@Override
	public void run(String... args) throws Exception {
		ChatRoom chatRoom = new ChatRoom();
		chatRoom.setChatName("Public");

		if (chatRoomRepository.existsByChatNameIgnoreCase(chatRoom.getChatName())) {
			System.out.println("Chat room 'Public' already exists");
		} else {
			chatRoomRepository.save(chatRoom);
			System.out.println("Chat room 'Public' created");
		}
	}

}
