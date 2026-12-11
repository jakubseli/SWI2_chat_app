package cz.chatapp.backend.model.dto;

import lombok.Getter;

@Getter
public class RegistrationRequest {
    private String username;
    private String password;
}
