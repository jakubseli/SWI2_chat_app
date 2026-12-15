package cz.chatapp.desktop.model;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InboxTest {
    private final Inbox inbox = new Inbox();

    private static ChatMessage message(int id, int room, String sender) {
        return new ChatMessage(id, room, sender, false, "text " + id, "2026-12-15T10:00:00Z");
    }

    @Test
    void keepsEachMessageOnceInSendOrder() {
        inbox.add(List.of(message(3, 1, "bob"), message(1, 1, "bob")));
        Set<Integer> changed = inbox.add(List.of(message(1, 1, "bob"), message(2, 1, "alice")));

        assertEquals(Set.of(1), changed);
        assertEquals(List.of(1, 2, 3), inbox.messages(1).stream().map(ChatMessage::messageId).toList());
        assertEquals(Set.of(), inbox.add(List.of(message(2, 1, "alice"))));
    }

    @Test
    void countsUnreadMessagesFromOthersOnly() {
        inbox.add(List.of(message(1, 1, "bob"), message(2, 1, "alice"), message(3, 1, "bob")));
        assertEquals(2, inbox.unread(1, "alice"));

        inbox.markRead(1);
        assertEquals(0, inbox.unread(1, "alice"));

        inbox.add(List.of(message(4, 1, "bob")));
        assertEquals(1, inbox.unread(1, "alice"));
        assertEquals(0, inbox.unread(99, "alice"));
    }

    @Test
    void ignoresMessagesWithoutRoomOrId() {
        assertEquals(Set.of(), inbox.add(List.of(
                new ChatMessage(null, 1, "bob", false, "x", "2026-12-15T10:00:00Z"),
                new ChatMessage(5, null, "bob", false, "x", "2026-12-15T10:00:00Z"))));
    }

    @Test
    void forgetDropsTheRoom() {
        inbox.add(List.of(message(1, 2, "bob")));
        inbox.forget(2);
        assertEquals(List.of(), inbox.messages(2));
    }
}
