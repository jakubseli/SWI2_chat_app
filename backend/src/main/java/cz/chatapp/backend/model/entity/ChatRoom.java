package cz.chatapp.backend.model.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/** A group room, or a direct chat between two users. */
@Entity
@Getter
@Setter
public class ChatRoom {
    public static final String PUBLIC_ROOM_NAME = "Public";
    public static final int MAX_NAME_LENGTH = 50;

    @Id
    @GeneratedValue(strategy = GenerationType.AUTO)
    private Integer roomId;

    @ManyToMany(mappedBy = "joinedRooms")
    private List<ChatUser> joinedUsers = new ArrayList<>();

    @OneToMany(mappedBy = "chatRoom")
    private List<Message> messages = new ArrayList<>();

    /** Null for direct chats: they are shown under the other person's name. */
    private String chatName;

    /** A private chat between exactly two users. */
    @ColumnDefault("false") // fills the column for rooms created before it existed
    @Column(nullable = false)
    private boolean direct;

    /** The room everyone shares, guests included. */
    public boolean isPublicRoom() {
        return !direct && PUBLIC_ROOM_NAME.equalsIgnoreCase(chatName);
    }

    public boolean hasMember(UUID userId) {
        return joinedUsers.stream().anyMatch(user -> user.getUserId().equals(userId));
    }

    /** Who may read and write here: the members, and anyone in the Public room. */
    public boolean isOpenTo(UUID userId) {
        return isPublicRoom() || hasMember(userId);
    }

    /** A direct chat is named after the other person, so each side sees a different name. */
    public String displayNameFor(UUID viewerId) {
        if (!direct) {
            return chatName;
        }
        return joinedUsers.stream()
                .filter(user -> !user.getUserId().equals(viewerId))
                .map(ChatUser::getUsername)
                .findFirst()
                .orElse("Unknown");
    }
}
