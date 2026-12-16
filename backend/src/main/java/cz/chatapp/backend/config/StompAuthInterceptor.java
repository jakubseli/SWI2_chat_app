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

/** Guests log in too (POST /api/auth/guest), so a CONNECT without a valid token is always refused. */
@Component
@AllArgsConstructor
public class StompAuthInterceptor implements ChannelInterceptor {
    private final SessionService sessionService;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && StompCommand.CONNECT.equals(accessor.getCommand())) {
            String token = accessor.getFirstNativeHeader(HttpHeaders.AUTHORIZATION);
            UserToken user = sessionService.find(token)
                    .orElseThrow(() -> new MessageDeliveryException("Not logged in or the login expired"));
            Principal principal = user::getUsername;
            accessor.setUser(principal);
        }
        return message;
    }
}
