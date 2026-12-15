package cz.chatapp.desktop.model;

/** A group room, or a direct chat (then {@code name} is the other person). */
public record Room(int roomId, String name, boolean direct) {
    public static final String PUBLIC_ROOM_NAME = "Public";

    public boolean isPublic() {
        return !direct && PUBLIC_ROOM_NAME.equals(name);
    }
}
