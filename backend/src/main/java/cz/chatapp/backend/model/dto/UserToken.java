package cz.chatapp.backend.model.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.UUID;

/** Returned by login. Clients send {@code token} back in the Authorization header. */
@Data
@AllArgsConstructor
public class UserToken {
    private UUID userId;
    private String username;
    private String token;
    private boolean guest;
}
