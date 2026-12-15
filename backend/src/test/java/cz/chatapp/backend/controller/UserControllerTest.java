package cz.chatapp.backend.controller;

import cz.chatapp.backend.exception.UnauthorizedException;
import cz.chatapp.backend.exception.UsernameTakenException;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.service.SessionService;
import cz.chatapp.backend.service.UserService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Checks the HTTP status codes and messages clients get back from /api/auth. */
@WebMvcTest(UserController.class)
@Import(SessionService.class) // the real one: LoggedInUserResolver checks tokens with it
class UserControllerTest {
    @Autowired MockMvc mvc;
    @MockitoBean UserService userService;

    private ResultActions postJson(String url, String json) throws Exception {
        return mvc.perform(post(url).contentType(MediaType.APPLICATION_JSON).content(json));
    }

    @Test
    void registerReturns201() throws Exception {
        postJson("/api/auth/register", "{\"username\":\"alice\",\"password\":\"secret\"}")
                .andExpect(status().isCreated());
        verify(userService).registerUser("alice", "secret");
    }

    @Test
    void registerReturns409WhenUsernameTaken() throws Exception {
        doThrow(new UsernameTakenException("alice")).when(userService).registerUser("alice", "secret");
        postJson("/api/auth/register", "{\"username\":\"alice\",\"password\":\"secret\"}")
                .andExpect(status().isConflict())
                .andExpect(content().string("Username 'alice' is already taken"));
    }

    @Test
    void registerReturns400ForBlankUsername() throws Exception {
        postJson("/api/auth/register", "{\"username\":\"  \",\"password\":\"secret\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Username is required"));
        verify(userService, never()).registerUser(any(), any());
    }

    @Test
    void loginReturnsToken() throws Exception {
        when(userService.login("alice", "secret"))
                .thenReturn(new UserToken(UUID.randomUUID(), "alice", "the-token", false));
        postJson("/api/auth/login", "{\"username\":\"alice\",\"password\":\"secret\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("the-token"));
    }

    @Test
    void loginReturns401ForWrongPassword() throws Exception {
        when(userService.login("alice", "wrong"))
                .thenThrow(new UnauthorizedException("Wrong username or password"));
        postJson("/api/auth/login", "{\"username\":\"alice\",\"password\":\"wrong\"}")
                .andExpect(status().isUnauthorized())
                .andExpect(content().string("Wrong username or password"));
    }

    @Test
    void guestWithBlankNicknameReturns400() throws Exception {
        postJson("/api/auth/guest", "{\"nickname\":\"\"}")
                .andExpect(status().isBadRequest())
                .andExpect(content().string("Nickname is required"));
    }

    @Test
    void userListNeedsALogin() throws Exception {
        mvc.perform(get("/api/users")).andExpect(status().isUnauthorized());
    }
}
