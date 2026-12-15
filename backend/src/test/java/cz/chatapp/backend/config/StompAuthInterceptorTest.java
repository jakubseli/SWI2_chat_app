package cz.chatapp.backend.config;

import cz.chatapp.backend.model.entity.ChatUser;
import cz.chatapp.backend.service.SessionService;
import org.junit.jupiter.api.Test;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.messaging.support.MessageHeaderAccessor;

import java.security.Principal;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class StompAuthInterceptorTest {
    private final SessionService sessions = new SessionService();
    private final StompAuthInterceptor interceptor = new StompAuthInterceptor(sessions);

    private static Message<byte[]> connectFrame(String token) {
        StompHeaderAccessor accessor = StompHeaderAccessor.create(StompCommand.CONNECT);
        if (token != null) {
            accessor.setNativeHeader("Authorization", token);
        }
        accessor.setLeaveMutable(true);
        return MessageBuilder.createMessage(new byte[0], accessor.getMessageHeaders());
    }

    private static Principal userOf(Message<?> message) {
        return MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class).getUser();
    }

    private String loginAlice() {
        ChatUser alice = new ChatUser();
        alice.setUserId(UUID.randomUUID());
        alice.setUsername("alice");
        return sessions.start(alice).getToken();
    }

    @Test
    void validTokenMakesTheConnectionAlice() {
        Message<byte[]> connect = connectFrame(loginAlice());
        interceptor.preSend(connect, null);
        assertThat(userOf(connect).getName()).isEqualTo("alice");
    }

    @Test
    void noTokenIsRefused() {
        // guests log in too, so a connection without a token is never allowed
        assertThatThrownBy(() -> interceptor.preSend(connectFrame(null), null))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void unknownTokenIsRefused() {
        assertThatThrownBy(() -> interceptor.preSend(connectFrame("made-up-token"), null))
                .isInstanceOf(MessageDeliveryException.class);
    }

    @Test
    void tokenStopsWorkingAfterLogout() {
        String token = loginAlice();
        sessions.end(token);
        assertThatThrownBy(() -> interceptor.preSend(connectFrame(token), null))
                .isInstanceOf(MessageDeliveryException.class);
    }
}
