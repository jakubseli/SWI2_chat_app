package cz.chatapp.backend.exception;

/** Logged in, but not allowed to do this (e.g. a guest creating a room, a non-member reading a room). */
public class ForbiddenException extends RuntimeException {
    public ForbiddenException(String message) {
        super(message);
    }
}
