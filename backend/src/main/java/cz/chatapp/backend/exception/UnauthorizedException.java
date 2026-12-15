package cz.chatapp.backend.exception;

/** Wrong login, or a missing or unknown session token. */
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}
