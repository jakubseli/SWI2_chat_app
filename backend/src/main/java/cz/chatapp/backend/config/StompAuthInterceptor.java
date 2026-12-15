package cz.chatapp.backend.config;

import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.service.SessionService;
import lombok.AllArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.stereotype.Component;

import java.security.Principal;

/**
 * Checks the login token a client sends in the STOMP CONNECT frame (header "Authorization")
 * and remembers the user for the rest of the WebSocket session.
 * Without a token the session stays anonymous: it can read rooms but not send.
 * A wrong token is refused, so the client knows to log in again.
 */
@Component
@AllArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {
    private final SessionService sessionService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String token = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
            if (token != null) {
                UserToken user = sessionService.find(token)
                        .orElseThrow(() -> new MessageDeliveryException("Not logged in or the login expired"));
                Principal principal = user::getUsername;
                accessor.setUser(principal);
            }
        }
        return message;
    }
}
