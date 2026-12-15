package cz.chatapp.backend.service;

import cz.chatapp.backend.exception.ForbiddenException;
import cz.chatapp.backend.exception.NotFoundException;
import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.ChatUserRepository;
import cz.chatapp.backend.model.MessageRepository;
import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.model.entity.ChatRoom;
import cz.chatapp.backend.model.entity.ChatUser;
import cz.chatapp.backend.model.entity.Message;
import lombok.AllArgsConstructor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Date;

/**
 * Sending a message: save it, put it into the members' RabbitMQ queues, then tell the
 * connected clients over WebSocket to pick it up (GET /api/queue).
 */
@AllArgsConstructor
@Service
public class ChatMessageService {
    /** Every client listens here; guests read Public messages straight from it, as they have no queue. */
    public static final String PUBLIC_ROOM_TOPIC = "/chatroom/public";
    /** Members of other rooms get only the room id here (subscribed as /user/queue/notify). */
    public static final String NOTIFY_QUEUE = "/queue/notify";

    private final ChatUserRepository chatUserRepository;
    private final ChatRoomRepository chatRoomRepository;
    private final MessageRepository messageRepository;
    private final MessageQueueService messageQueueService;
    private final SimpMessagingTemplate messagingTemplate;

    /**
     * @return the message as stored: with its database id and the server's send time
     * @throws IllegalArgumentException if the content or sender is invalid
     * @throws NotFoundException if the room does not exist
     * @throws ForbiddenException if the sender is not in the room
     */
    @Transactional
    public PayloadMessage send(String senderName, Integer roomId, String content) {
        if (content == null || content.isBlank() || content.length() > Message.MAX_CONTENT_LENGTH) {
            throw new IllegalArgumentException(
                    "Message must have 1 to " + Message.MAX_CONTENT_LENGTH + " characters");
        }
        ChatUser sender = chatUserRepository.findChatUserByUsernameIgnoreCase(senderName);
        if (sender == null) {
            throw new IllegalArgumentException("Unknown sender: " + senderName);
        }
        if (roomId == null) {
            throw new IllegalArgumentException("Choose a room to send the message to");
        }
        ChatRoom room = chatRoomRepository.findById(roomId)
                .orElseThrow(() -> new NotFoundException("Unknown chat room: " + roomId));
        if (!room.isOpenTo(sender.getUserId())) {
            throw new ForbiddenException("Join the room to send messages there");
        }

        Message message = new Message();
        message.setChatUser(sender);
        message.setChatRoom(room);
        message.setContent(content);
        message.setSendTime(new Date());
        PayloadMessage saved = PayloadMessage.from(messageRepository.save(message));

        messageQueueService.publish(saved);
        if (room.isPublicRoom()) {
            messagingTemplate.convertAndSend(PUBLIC_ROOM_TOPIC, saved);
        } else {
            room.getJoinedUsers().forEach(member -> messagingTemplate.convertAndSendToUser(
                    member.getUsername(), NOTIFY_QUEUE, saved.getRoomId()));
        }
        return saved;
    }
}
