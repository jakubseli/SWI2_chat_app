package cz.chatapp.backend.controller;

import cz.chatapp.backend.model.entity.ChatRoom;
import cz.chatapp.backend.model.entity.ChatUser;
import cz.chatapp.backend.service.DbService;
import lombok.AllArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@AllArgsConstructor
@RestController
public class DbController {
    private DbService dbService;

    @GetMapping(value = "/users")
    public ResponseEntity<List<ChatUser>> getAllUsers()
    {
        return dbService.getAllUsers();
    }

    @GetMapping(value = "/chatrooms")
    public ResponseEntity<List<ChatRoom>> getAllRooms(@RequestParam String username) {
        return dbService.getAllRooms(username);
    }
}
