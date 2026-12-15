package cz.chatapp.backend.model.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Entity
@Data
public class ChatUser {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID userId;
    @Column(nullable = false)
    private String username;
    @JsonIgnore // never send passwords to clients (/users, /chatrooms)
    @Column(nullable = false)
    private String password;

    @ManyToMany
            @JoinTable(
                    name = "chat_member",
                    joinColumns = @JoinColumn(name = "user_id"),
                    inverseJoinColumns = @JoinColumn(name = "room_id")
            )
    List<ChatRoom> joinedRooms = new ArrayList<>();

    @OneToMany(mappedBy = "chatUser")
    private List<Message> messages = new ArrayList<>();

    public void addRoom(ChatRoom room) {
        this.joinedRooms.add(room);
        room.getJoinedUsers().add(this);
    }

    public void addMessage(Message message) {
        this.messages.add(message);
        message.setChatUser(this);
    }
}
