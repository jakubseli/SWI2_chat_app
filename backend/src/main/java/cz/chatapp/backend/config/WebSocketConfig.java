package cz.chatapp.backend.config;

import lombok.AllArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

@Configuration
@EnableWebSocketMessageBroker
@AllArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {
    private final StompAuthInterceptor stompAuthInterceptor;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        // http://localhost:8081/ws
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*").withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.setApplicationDestinationPrefixes("/app");
        // /chatroom/{id}: everyone in a room; /queue/...: one user (subscribe as /user/queue/...)
        registry.enableSimpleBroker("/chatroom", "/queue");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(stompAuthInterceptor);
        // One thread handles incoming messages in arrival order, so each client's messages are saved
        // in the order sent. (setPreserveReceiveOrder would do that too, but in Spring 7.1 it swallows
        // the ERROR frame for a refused login, so the client would wait forever.)
        // shortcut: one thread for all clients, raise the pool size with another ordering fix if it becomes a bottleneck
        registration.taskExecutor().corePoolSize(1).maxPoolSize(1);
    }
}
