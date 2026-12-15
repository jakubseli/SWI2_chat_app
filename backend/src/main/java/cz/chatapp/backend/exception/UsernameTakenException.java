package cz.chatapp.backend.exception;

public class UsernameTakenException extends ConflictException {
    public UsernameTakenException(String username) {
        super("Username '" + username + "' is already taken");
    }
}
