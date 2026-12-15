package cz.chatapp.backend.controller;

import cz.chatapp.backend.model.dto.ChatRoomDto;
import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.model.dto.UserDto;
import cz.chatapp.backend.service.DbService;
import lombok.AllArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@AllArgsConstructor
@RestController
public class DbController {
    private final DbService dbService;

    @GetMapping(value = "/users")
    public List<UserDto> getAllUsers() {
        return dbService.getAllUsers();
    }

    @GetMapping(value = "/chatrooms")
    public List<ChatRoomDto> getAllRooms(@RequestParam String username) {
        return dbService.getAllRooms(username);
    }

    @GetMapping(value = "/chatrooms/{roomId}/messages")
    public List<PayloadMessage> getRoomMessages(@PathVariable Integer roomId) {
        return dbService.getRoomMessages(roomId);
    }
}
