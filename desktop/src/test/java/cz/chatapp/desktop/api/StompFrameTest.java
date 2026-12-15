package cz.chatapp.desktop.api;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class StompFrameTest {

    @Test
    void encodesCommandHeadersBodyAndNul() {
        String text = new StompFrame("SEND", Map.of("destination", "/app/message"), "{\"x\":1}").encode();
        assertEquals("SEND\ndestination:/app/message\n\n{\"x\":1}\0", text);
    }

    @Test
    void parsesAMessageFrame() {
        List<StompFrame> frames = StompFrame.parseAll(
                "MESSAGE\ndestination:/user/queue/notify\nsubscription:sub-1\nmessage-id:9\n\n5\0");
        assertEquals(1, frames.size());
        StompFrame frame = frames.get(0);
        assertEquals("MESSAGE", frame.command());
        assertEquals("sub-1", frame.headers().get("subscription"));
        assertEquals("5", frame.body());
    }

    @Test
    void unescapesHeadersAndHandlesCrLf() {
        StompFrame frame = StompFrame.parseAll("ERROR\r\nmessage:Not logged in\\c try again\r\n\r\n\0").get(0);
        assertEquals("ERROR", frame.command());
        assertEquals("Not logged in: try again", frame.headers().get("message"));
    }

    @Test
    void skipsHeartBeatsAndReadsSeveralFrames() {
        List<StompFrame> frames = StompFrame.parseAll("\n\nCONNECTED\nversion:1.2\n\n\0\nMESSAGE\nsubscription:a\n\nhi\0");
        assertEquals(List.of("CONNECTED", "MESSAGE"), frames.stream().map(StompFrame::command).toList());
        assertTrue(StompFrame.parseAll("\n").isEmpty());
    }

    @Test
    void roundTrip() {
        StompFrame original = new StompFrame("SUBSCRIBE", Map.of("id", "sub-0", "destination", "/chatroom/public"), "");
        StompFrame parsed = StompFrame.parseAll(original.encode()).get(0);
        assertEquals(original, parsed);
    }
}
