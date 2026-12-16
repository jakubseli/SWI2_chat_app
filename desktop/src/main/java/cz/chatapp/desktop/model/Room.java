package cz.chatapp.desktop.model;

public record Room(int roomId, String name, boolean direct) {
    public static final String PUBLIC_ROOM_NAME = "Public";

    public boolean isPublic() {
        return !direct && PUBLIC_ROOM_NAME.equals(name);
    }
}
