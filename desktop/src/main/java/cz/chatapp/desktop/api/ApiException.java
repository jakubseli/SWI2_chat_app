package cz.chatapp.desktop.api;

/** The server refused a request; {@code getMessage()} is its plain-text explanation. */
public class ApiException extends RuntimeException {
    private final int status;

    public ApiException(int status, String message) {
        super(message);
        this.status = status;
    }

    public int status() {
        return status;
    }
}
