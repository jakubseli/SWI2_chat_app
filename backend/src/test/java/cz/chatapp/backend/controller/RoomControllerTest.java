package cz.chatapp.backend.controller;

import cz.chatapp.backend.exception.ForbiddenException;
import cz.chatapp.backend.model.dto.ChatRoomDto;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.model.entity.ChatUser;
import cz.chatapp.backend.service.RoomService;
import cz.chatapp.backend.service.SessionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks that /api/rooms needs a login and maps errors to the right status codes. */
@WebMvcTest(RoomController.class)
@Import(SessionService.class)
class RoomControllerTest {
    @Autowired MockMvc mvc;
    @Autowired SessionService sessions;
    @MockitoBean RoomService roomService;

    private String token;

    @BeforeEach
    void logIn() {
        ChatUser alice = new ChatUser();
        alice.setUserId(UUID.randomUUID());
        alice.setUsername("alice");
        token = sessions.start(alice).getToken();
    }

    @Test
    void roomsNeedALogin() throws Exception {
        mvc.perform(get("/api/rooms")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/rooms").header("Authorization", "made-up")).andExpect(status().isUnauthorized());
    }

    @Test
    void createReturns201WithTheRoom() throws Exception {
        when(roomService.createRoom(any(UserToken.class), eq("Games")))
                .thenReturn(new ChatRoomDto(10, "Games", false));
        mvc.perform(post("/api/rooms").header("Authorization", token)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"name\":\"Games\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.roomId").value(10));
    }

    @Test
    void forbiddenBecomes403() throws Exception {
        when(roomService.history(any(UserToken.class), eq(6)))
                .thenThrow(new ForbiddenException("Join the room to read its messages"));
        mvc.perform(get("/api/rooms/6/messages").header("Authorization", token))
                .andExpect(status().isForbidden())
                .andExpect(content().string("Join the room to read its messages"));
    }
}
