package cz.chatapp.backend.model.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Getter
@Setter
public class ChatUser {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID userId;
    @Column(nullable = false)
    private String username;
    @JsonIgnore // never send passwords to clients
    @Column(nullable = false)
    private String password; // BCrypt hash

    /** Guests chat only in the Public room and cannot log in with a password. */
    @ColumnDefault("false") // fills the column for users created before it existed
    @Column(nullable = false)
    private boolean guest;

    @ManyToMany
    @JoinTable(
            name = "chat_member",
            joinColumns = @JoinColumn(name = "user_id"),
            inverseJoinColumns = @JoinColumn(name = "room_id")
    )
    private List<ChatRoom> joinedRooms = new ArrayList<>();

    @OneToMany(mappedBy = "chatUser")
    private List<Message> messages = new ArrayList<>();

    public void addRoom(ChatRoom room) {
        this.joinedRooms.add(room);
        room.getJoinedUsers().add(this);
    }

    public void leaveRoom(ChatRoom room) {
        // compared by id: entities have no equals()
        joinedRooms.removeIf(joined -> joined.getRoomId().equals(room.getRoomId()));
        room.getJoinedUsers().removeIf(member -> member.getUserId().equals(userId));
    }
}
