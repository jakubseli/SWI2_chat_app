package cz.chatapp.backend.model.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;

@Getter
public class RegistrationRequest {
    @NotBlank(message = "Username is required")
    @Size(max = 50, message = "Username can have at most 50 characters")
    private String username;

    @NotBlank(message = "Password is required")
    @Size(max = 72, message = "Password can have at most 72 characters") // BCrypt's limit
    private String password;
}
