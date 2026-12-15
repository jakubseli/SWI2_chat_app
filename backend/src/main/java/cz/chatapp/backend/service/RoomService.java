package cz.chatapp.backend.service;

import cz.chatapp.backend.exception.ConflictException;
import cz.chatapp.backend.exception.ForbiddenException;
import cz.chatapp.backend.exception.NotFoundException;
import cz.chatapp.backend.model.ChatRoomRepository;
import cz.chatapp.backend.model.ChatUserRepository;
import cz.chatapp.backend.model.MessageRepository;
import cz.chatapp.backend.model.dto.ChatRoomDto;
import cz.chatapp.backend.model.dto.PayloadMessage;
import cz.chatapp.backend.model.dto.UserToken;
import cz.chatapp.backend.model.entity.ChatRoom;
import cz.chatapp.backend.model.entity.ChatUser;
import lombok.AllArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Group rooms (create, join, leave), direct chats and room history. */
@AllArgsConstructor
@Service
@Transactional
public class RoomService {
    private final ChatRoomRepository chatRoomRepository;
    private final ChatUserRepository chatUserRepository;
    private final MessageRepository messageRepository;
    private final MessageQueueService messageQueueService;

    /** The rooms and direct chats in the user's sidebar; guests only have the Public room. */
    @Transactional(readOnly = true)
    public List<ChatRoomDto> myRooms(UserToken user) {
        List<ChatRoom> rooms = user.isGuest()
                ? List.of(chatRoomRepository.findByChatNameIgnoreCase(ChatRoom.PUBLIC_ROOM_NAME))
                : chatRoomRepository.findByJoinedUsers_UserId(user.getUserId());
        return rooms.stream().map(room -> ChatRoomDto.from(room, user.getUserId())).toList();
    }

    /** Every group room, to browse and join. Direct chats are never listed. */
    @Transactional(readOnly = true)
    public List<ChatRoomDto> groupRooms(UserToken user) {
        return chatRoomRepository.findByDirectFalseOrderByChatNameAsc().stream()
                .map(room -> ChatRoomDto.from(room, user.getUserId()))
                .toList();
    }

    public ChatRoomDto createRoom(UserToken user, String name) {
        ChatUser creator = registeredUser(user);
        String roomName = name.trim();
        if (chatRoomRepository.existsByChatNameIgnoreCase(roomName)) {
            throw new ConflictException("A room called '" + roomName + "' already exists");
        }
        ChatRoom room = new ChatRoom();
        room.setChatName(roomName);
        room = chatRoomRepository.save(room);
        join(creator, room);
        return ChatRoomDto.from(room, creator.getUserId());
    }

    public ChatRoomDto joinRoom(UserToken user, Integer roomId) {
        ChatUser member = registeredUser(user);
        ChatRoom room = room(roomId);
        if (room.isDirect()) {
            throw new ForbiddenException("This is a private chat");
        }
        if (!room.hasMember(member.getUserId())) {
            join(member, room);
        }
        return ChatRoomDto.from(room, member.getUserId());
    }

    public void leaveRoom(UserToken user, Integer roomId) {
        ChatUser member = registeredUser(user);
        ChatRoom room = room(roomId);
        if (room.isPublicRoom() || room.isDirect()) {
            throw new ForbiddenException("You can't leave this chat");
        }
        member.leaveRoom(room);
        messageQueueService.unbindFromRoom(member.getUserId(), roomId);
    }

    /** The direct chat between the user and {@code username}, created on first use. */
    public ChatRoomDto openDirectChat(UserToken user, String username) {
        ChatUser me = registeredUser(user);
        ChatUser other = chatUserRepository.findChatUserByUsernameIgnoreCase(username);
        if (other == null || other.isGuest()) {
            throw new NotFoundException("There is no user called '" + username + "'");
        }
        if (other.getUserId().equals(me.getUserId())) {
            throw new IllegalArgumentException("You can't start a chat with yourself");
        }
        ChatRoom room = chatRoomRepository.findDirectRoom(me.getUserId(), other.getUserId())
                .orElseGet(() -> {
                    ChatRoom created = new ChatRoom();
                    created.setDirect(true);
                    created = chatRoomRepository.save(created);
                    join(me, created);
                    join(other, created);
                    return created;
                });
        return ChatRoomDto.from(room, me.getUserId());
    }

    // shortcut: returns the whole history, add paging when rooms get thousands of messages
    @Transactional(readOnly = true)
    public List<PayloadMessage> history(UserToken user, Integer roomId) {
        if (!room(roomId).isOpenTo(user.getUserId())) {
            throw new ForbiddenException("Join the room to read its messages");
        }
        return messageRepository.findByChatRoom_RoomIdOrderBySendTimeAscMessageIdAsc(roomId).stream()
                .map(PayloadMessage::from)
                .toList();
    }

    private void join(ChatUser user, ChatRoom room) {
        user.addRoom(room); // saved on commit: the user is loaded in this transaction
        messageQueueService.bindToRoom(user.getUserId(), room.getRoomId());
    }

    private ChatRoom room(Integer roomId) {
        return chatRoomRepository.findById(roomId)
                .orElseThrow(() -> new NotFoundException("Unknown chat room: " + roomId));
    }

    private ChatUser registeredUser(UserToken user) {
        if (user.isGuest()) {
            throw new ForbiddenException("Guests can only chat in the Public room. Sign up to do more.");
        }
        return chatUserRepository.findById(user.getUserId())
                .orElseThrow(() -> new NotFoundException("Your account no longer exists"));
    }
}
