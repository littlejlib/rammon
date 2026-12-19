package littlejlib.rammon.fx;

import javafx.scene.paint.Color;
import javafx.scene.text.*;
import littlejlib.rammon.card.Level;
import littlejlib.rammon.picture.Kind;

import static javafx.scene.paint.Color.web;

/// The window's colours and letters. Green, amber and red are states and nothing else: apps are blue, Windows grey, cached files teal.
final class Ink {

    static final Color BACK = web("#111318"), PANEL = web("#161a22"), EDGE = web("#2c333f"), TEXT = web("#e6e9ee"), SOFT = web("#c3cad4"), DIM = web("#98a1ae"),
        PICK = web("#e8c547"), CHOSEN = web("#263c57"), TRACK = web("#39434f"), BUSY = web("#87CEEB"), ALARM = web("#C62828"),
        LIT = web("#5a9fe6"), ON_LIT = web("#08131f"), FREE = web("#1a212b"), FREE_EDGE = web("#313a47"), FREE_TEXT = web("#a9c9ae");

    static Color block(Kind kind, boolean inner) {
        return switch (kind) {
            case WINDOWS, RESERVED -> web(inner ? "#39414d" : "#4b5563");
            case CACHE -> web(inner ? "#11594c" : "#16806c");
            case FREE -> FREE;
            default -> web(inner ? "#25609d" : "#2f78c4");
        };
    }

    static Color of(Level level) {
        return switch (level) {
            case PLAIN -> Color.WHITE;
            case FINE -> web("#44FF44");
            case CAREFUL -> web("#FFB020");
            case TOO_MUCH -> web("#FF6B60");
        };
    }

    static Color bar(Level level) { return level == Level.PLAIN ? BUSY : of(level); }

    static Font font(double size, boolean bold) { return Font.font("Segoe UI", bold ? FontWeight.BOLD : FontWeight.NORMAL, size); }
}
