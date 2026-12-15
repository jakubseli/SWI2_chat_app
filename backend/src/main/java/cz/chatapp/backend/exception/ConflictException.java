package cz.chatapp.backend.exception;

/** The name (of a user or a room) is already taken. */
public class ConflictException extends RuntimeException {
    public ConflictException(String message) {
        super(message);
    }
}
