package cz.chatapp.desktop.model;

import java.util.*;

/**
 * The messages this client has, per room: without duplicates (a message can come from the
 * history, the queue and the WebSocket) and in the order they were sent, plus what is unread.
 * Used from the JavaFX thread only.
 */
public class Inbox {
    private final Map<Integer, TreeMap<Integer, ChatMessage>> rooms = new HashMap<>();
    private final Map<Integer, Integer> lastRead = new HashMap<>();

    /** @return the rooms that got at least one new message */
    public Set<Integer> add(Collection<ChatMessage> messages) {
        Set<Integer> changed = new HashSet<>();
        for (ChatMessage message : messages) {
            if (message.roomId() == null || message.messageId() == null) {
                continue; // e.g. left in a queue by an older server version
            }
            TreeMap<Integer, ChatMessage> room = rooms.computeIfAbsent(message.roomId(), id -> new TreeMap<>());
            if (room.putIfAbsent(message.messageId(), message) == null) {
                changed.add(message.roomId());
            }
        }
        return changed;
    }

    public List<ChatMessage> messages(int roomId) {
        TreeMap<Integer, ChatMessage> room = rooms.get(roomId);
        return room == null ? List.of() : List.copyOf(room.values());
    }

    public void markRead(int roomId) {
        TreeMap<Integer, ChatMessage> room = rooms.get(roomId);
        if (room != null && !room.isEmpty()) {
            lastRead.put(roomId, room.lastKey());
        }
    }

    /** Messages from others that arrived after the room was last read. */
    public int unread(int roomId, String me) {
        TreeMap<Integer, ChatMessage> room = rooms.get(roomId);
        if (room == null) {
            return 0;
        }
        return (int) room.tailMap(lastRead.getOrDefault(roomId, 0), false).values().stream()
                .filter(message -> !message.senderName().equals(me))
                .count();
    }

    public void forget(int roomId) {
        rooms.remove(roomId);
        lastRead.remove(roomId);
    }
}
