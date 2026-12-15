package cz.chatapp.backend.service;

import cz.chatapp.backend.config.RabbitMQConfig;
import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.ChatUserRepository;
import cz.chatapp.backend.model.MessageRepository;
import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.model.entity.ChatUser;
import cz.chatapp.backend.model.entity.Message;
import lombok.AllArgsConstructor;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Service;

import java.util.Date;

@AllArgsConstructor
@Service
public class ChatMessageService {
    private final RabbitTemplate rabbitTemplate;
    private final ChatUserRepository chatUserRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final MessageRepository messageRepository;

    public void broadcastMessage(PayloadMessage message) {
        rabbitTemplate.convertAndSend(
                RabbitMQConfig.CHATROOM_EXCHANGE, "", message);
    }

    /**
     * Saves a message sent by a client. Returns it as stored: with its database id
     * and the server's send time (the client's date is ignored).
     *
     * @throws IllegalArgumentException if the content, sender or room is invalid
     */
    public PayloadMessage saveMessage(PayloadMessage payload) {
        String content = payload.getContent();
        if (content == null || content.isBlank() || content.length() > Message.MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException(
                    "Message must have 1 to " + Message.MAX_CONTENT_LENGTH + " characters");
        }
        ChatUser sender = chatUserRepository.findChatUserByUsernameIgnoreCase(payload.getSenderName());
        if (sender == null) {
            throw new IllegalArgumentException("Unknown sender: " + payload.getSenderName());
        }
        // Integer.valueOf throws NumberFormatException, an IllegalArgumentException, on a bad id
        Integer roomId = Integer.valueOf(payload.getReceiverChatRoomId());

        Message message = new Message();
        message.setChatUser(sender);
        message.setChatRoom(chatRoomRepository.findById(roomId)
                .orElseThrow(() -> new IllegalArgumentException("Unknown chat room: " + roomId)));
        message.setContent(content);
        message.setSendTime(new Date());
        return PayloadMessage.from(messageRepository.save(message));
    }
}
