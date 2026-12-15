package cz.chatapp.desktop.api;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * One STOMP 1.2 frame: a command line, header lines, an empty line, the body and a NUL byte.
 * Only what this client needs: no header escaping when sending (our values never contain ':' or newlines).
 */
public record StompFrame(String command, Map<String, String> headers, String body) {

    public StompFrame {
        headers = Collections.unmodifiableMap(new LinkedHashMap<>(headers));
        body = body == null ? "" : body;
    }

    public String encode() {
        StringBuilder text = new StringBuilder(command).append('\n');
        headers.forEach((name, value) -> text.append(name).append(':').append(value).append('\n'));
        return text.append('\n').append(body).append('\0').toString();
    }

    /** Every frame in a WebSocket message; empty lines between frames are heart-beats and are skipped. */
    public static List<StompFrame> parseAll(String text) {
        List<StompFrame> frames = new ArrayList<>();
        for (String part : text.split("\0")) {
            String frame = part.stripLeading();
            if (!frame.isEmpty()) {
                frames.add(parse(frame));
            }
        }
        return frames;
    }

    private static StompFrame parse(String frame) {
        String normalized = frame.replace("\r\n", "\n");
        int headerEnd = normalized.indexOf("\n\n");
        String head = headerEnd < 0 ? normalized : normalized.substring(0, headerEnd);
        String body = headerEnd < 0 ? "" : normalized.substring(headerEnd + 2);

        String[] lines = head.split("\n");
        Map<String, String> headers = new LinkedHashMap<>();
        for (int i = 1; i < lines.length; i++) {
            int colon = lines[i].indexOf(':');
            if (colon > 0) {
                // STOMP 1.2: the first occurrence of a repeated header wins
                headers.putIfAbsent(lines[i].substring(0, colon), unescape(lines[i].substring(colon + 1)));
            }
        }
        return new StompFrame(lines[0].trim(), headers, body);
    }

    private static String unescape(String value) {
        return value.replace("\\c", ":").replace("\\n", "\n").replace("\\r", "\r").replace("\\\\", "\\");
    }
}
