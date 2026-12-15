package cz.chatapp.desktop.ui;

import javafx.scene.control.Label;
import javafx.scene.layout.StackPane;
import javafx.scene.paint.Color;
import javafx.scene.shape.Circle;

/** A colored circle with the first letter of a name, the same color as in the web app. */
final class Avatars {
    private Avatars() {
    }

    static StackPane of(String name, double size) {
        Circle circle = new Circle(size / 2, color(name));
        Label letter = new Label(name.isBlank() ? "?" : name.trim().substring(0, 1).toUpperCase());
        letter.setStyle("-fx-text-fill: white; -fx-font-weight: bold; -fx-font-size: " + size * 0.42 + "px;");
        StackPane avatar = new StackPane(circle, letter);
        avatar.setMinSize(size, size);
        avatar.setMaxSize(size, size);
        return avatar;
    }

    static Color color(String name) {
        int hash = 0;
        for (char ch : name.toCharArray()) {
            hash = hash * 31 + ch; // same as the web app's nameColor, so a person looks the same everywhere
        }
        return Color.hsb(Math.abs(hash) % 360, 0.71, 0.70);
    }
}
