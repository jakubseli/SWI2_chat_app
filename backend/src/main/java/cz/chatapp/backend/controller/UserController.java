package cz.chatapp.backend.controller;

import cz.chatapp.backend.model.dto.GuestRequest;
import cz.chatapp.backend.model.dto.LoginRequest;
import cz.chatapp.backend.model.dto.RegistrationRequest;
import cz.chatapp.backend.model.dto.UserDto;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.service.UserService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * A {@link UserToken} parameter means "logged in only" (see LoggedInUserResolver).
 * Errors (400, 401, 409) are turned into responses by {@link RestErrorHandler}.
 */
@RestController
@AllArgsConstructor
public class UserController {
    private final UserService userService;

    @PostMapping("/api/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public String registerUser(@Valid @RequestBody RegistrationRequest request) {
        userService.registerUser(request.getUsername(), request.getPassword());
        return "User registered successfully!";
    }

    @PostMapping("/api/auth/login")
    public UserToken loginUser(@RequestBody LoginRequest request) {
        return userService.login(request.getUsername(), request.getPassword());
    }

    @PostMapping("/api/auth/guest")
    public UserToken loginAsGuest(@Valid @RequestBody GuestRequest request) {
        return userService.loginAsGuest(request.nickname());
    }

    @PostMapping("/api/auth/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutUser(UserToken user) {
        userService.logout(user.getToken());
    }

    @GetMapping("/api/users")
    public List<UserDto> registeredUsers(UserToken user) {
        return userService.registeredUsers();
    }
}
