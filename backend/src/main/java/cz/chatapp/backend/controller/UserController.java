package cz.chatapp.backend.controller;

import cz.chatapp.backend.model.dto.LoginRequest;
import cz.chatapp.backend.model.dto.RegistrationRequest;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.service.UserService;
import jakarta.validation.Valid;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/** Errors (400, 401, 409) are turned into responses by {@link RestErrorHandler}. */
@RestController
@RequestMapping("/api/auth")
@AllArgsConstructor
public class UserController {
    private final UserService userService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public String registerUser(@Valid @RequestBody RegistrationRequest request) {
        userService.registerUser(request.getUsername(), request.getPassword());
        return "User registered successfully!";
    }

    @PostMapping("/login")
    public UserToken loginUser(@RequestBody LoginRequest request) {
        return userService.login(request.getUsername(), request.getPassword());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logoutUser(@RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String token) {
        userService.logout(token);
    }
}
