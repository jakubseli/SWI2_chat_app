package cz.chatapp.backend.service;

import cz.chatapp.backend.exception.UnauthorizedException;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.model.entity.ChatUser;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Login sessions: a random token per login, so one user can be logged in
 * on several clients (web, desktop) at once.
 */
@Service
public class SessionService {
    // shortcut: tokens live in memory, so everyone logs in again after a backend restart; store them in the DB if that gets annoying
    private final Map<String, UserToken> sessions = new ConcurrentHashMap<>();

    public UserToken start(ChatUser user) {
        UserToken session = new UserToken(
                user.getUserId(), user.getUsername(), UUID.randomUUID().toString(), user.isGuest());
        sessions.put(session.getToken(), session);
        return session;
    }

    public Optional<UserToken> find(String token) {
        return token == null ? Optional.empty() : Optional.ofNullable(sessions.get(token));
    }

    public UserToken require(String token) {
        return find(token).orElseThrow(() -> new UnauthorizedException("Not logged in or the login expired"));
    }

    public void end(String token) {
        if (token != null) {
            sessions.remove(token);
        }
    }
}
