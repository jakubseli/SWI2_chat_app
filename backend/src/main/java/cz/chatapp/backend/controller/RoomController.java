package cz.chatapp.backend.controller;

import cz.chatapp.backend.model.dto.ChatRoomDto;
import cz.chatapp.backend.model.dto.CreateRoomRequest;
import cz.chatapp.backend.model.dto.DirectChatRequest;
import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.service.RoomService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/** Rooms and direct chats of the logged-in user (the UserToken parameter). */
@RestController
@RequestMapping("/api/rooms")
@AllArgsConstructor
public class RoomController {
    private final RoomService roomService;

    @GetMapping
    public List<ChatRoomDto> myRooms(UserToken user) {
        return roomService.myRooms(user);
    }

    @GetMapping("/all")
    public List<ChatRoomDto> groupRooms(UserToken user) {
        return roomService.groupRooms(user);
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ChatRoomDto createRoom(UserToken user, @Valid @RequestBody CreateRoomRequest request) {
        return roomService.createRoom(user, request.name());
    }

    @PostMapping("/{roomId}/join")
    public ChatRoomDto joinRoom(UserToken user, @PathVariable Integer roomId) {
        return roomService.joinRoom(user, roomId);
    }

    @PostMapping("/{roomId}/leave")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void leaveRoom(UserToken user, @PathVariable Integer roomId) {
        roomService.leaveRoom(user, roomId);
    }

    @PostMapping("/direct")
    public ChatRoomDto openDirectChat(UserToken user, @Valid @RequestBody DirectChatRequest request) {
        return roomService.openDirectChat(user, request.username());
    }

    @GetMapping("/{roomId}/messages")
    public List<PayloadMessage> history(UserToken user, @PathVariable Integer roomId) {
        return roomService.history(user, roomId);
    }
}
