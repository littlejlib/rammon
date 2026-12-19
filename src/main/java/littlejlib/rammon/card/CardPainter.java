package littlejlib.rammon.card;

import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import javafx.scene.text.*;

/// Draws the card in units (the taskbar's scale is applied around it): a heading, then a row per pair with load, RAM | Free and heat,
/// a thin bar under load and under free. Too much is white on a red block, seen without being read.
public final class CardPainter {

    public static final int WIDTH = 122;
    static final double HEAD = 9.5, ROW = 13.5, FOOT = 6, FIRST = 16.5, LINE_AT = 9;
    static final double NAME_X = 3, LOAD_RIGHT = 44.5, FREE_RIGHT = 68.5, FREE_CHIP = 21, GB_RIGHT = 94.5, HEAT_RIGHT = 121, HEAT_CHIP = 19;
    static final double LOAD_BAR = 21.5, LOAD_BAR_W = 23, FREE_BAR = 48.5, FREE_BAR_W = 46, BAR_BELOW = 6.2, BAR_H = 1.8;
    static final Font NAME = font(7.6), LOAD = font(9.5), FREE = font(9.5), GB = font(8.2), HEAT = font(10.5), HEADING = font(6.2);
    static final Color BACK = Color.web("#1E2A2E"), GRAY = Color.web("#B4BCC0"), FAINT = Color.web("#8E9AA0"), LINE = Color.web("#3A4A50"),
        BUSY = Color.web("#87CEEB"), BORROWS = Color.web("#9AA6AA"), GREEN = Color.web("#44FF44"), AMBER = Color.web("#FFB020"), RED = Color.web("#FF6B60"),
        ALARM = Color.web("#C62828");

    /// The row under a point of the card, or -1 above the first.
    static int rowAt(double y) { return y < FIRST - ROW / 2 ? -1 : (int) ((y - (FIRST - ROW / 2)) / ROW); }

    /// Where the load column begins; left of it are the names.
    static double loadStarts(double width) { return (LOAD_BAR - 1) * width / WIDTH; }

    /// Where the memory columns begin across a card of this width.
    static double memoryStarts(double width) { return (FREE_RIGHT - FREE_CHIP - 1) * width / WIDTH; }

    static Font font(double size) { return Font.font("Segoe UI", FontWeight.BOLD, size); }

    static void draw(GraphicsContext g, CardModel m, double width, double height) {
        g.setFill(BACK);
        g.fillRect(0, 0, width, height);
        g.setTextBaseline(VPos.CENTER);
        var s = width / WIDTH;
        text(g, "Load%", HEADING, FAINT, TextAlignment.RIGHT, LOAD_RIGHT * s, 5, 24);
        text(g, "RAM%", HEADING, FAINT, TextAlignment.LEFT, (FREE_RIGHT - FREE_CHIP) * s, 5, 19);
        text(g, "Free(GB)", HEADING, FAINT, TextAlignment.RIGHT, GB_RIGHT * s, 5, 27);
        text(g, "Temp °C", HEADING, FAINT, TextAlignment.RIGHT, width - 1.5, 5, 24);
        g.setFill(LINE);
        g.fillRect(2, LINE_AT, width - 4, 0.7);
        var y = FIRST;
        for (var r : m.rows()) {
            row(g, r, y, s);
            y += ROW;
        }
    }

    /// `s` stretches the columns over a vertical taskbar wider than the card.
    static void row(GraphicsContext g, Row r, double y, double s) {
        text(g, r.name(), NAME, GRAY, TextAlignment.LEFT, NAME_X, y, 19);
        if (r.load() >= 0) {
            text(g, r.load() + "%", LOAD, Color.WHITE, TextAlignment.RIGHT, LOAD_RIGHT * s, y, 27);
            bar(g, LOAD_BAR * s, y + BAR_BELOW, LOAD_BAR_W * s, r.load(), BUSY);
        }
        if (r.usedPercent() >= 0) {
            figure(g, r.usedPercent() + "%", FREE, r.memory(), FREE_RIGHT * s, y, FREE_CHIP);
            text(g, r.free(), GB, r.memory() == Level.FINE || r.memory() == Level.PLAIN ? Color.WHITE : color(r.memory()), TextAlignment.RIGHT, GB_RIGHT * s, y, 22);
            bar(g, FREE_BAR * s, y + BAR_BELOW, FREE_BAR_W * s, r.usedPercent(), r.memory() == Level.PLAIN ? BORROWS : color(r.memory()));
        }
        if (r.celsius() >= 0) figure(g, r.celsius() + "°", HEAT, r.heat(), HEAT_RIGHT * s, y, HEAT_CHIP);
    }

    static void figure(GraphicsContext g, String s, Font font, Level level, double right, double y, double chip) {
        if (level == Level.TOO_MUCH) {
            g.setFill(ALARM);
            g.fillRoundRect(right - chip, y - font.getSize() * 0.55, chip, font.getSize() * 1.1, 3.2, 3.2);
            text(g, s, font, Color.WHITE, TextAlignment.CENTER, right - chip / 2, y, chip - 1);
        } else text(g, s, font, level == Level.PLAIN ? Color.WHITE : color(level), TextAlignment.RIGHT, right - 0.5, y, chip + 6);
    }

    static void bar(GraphicsContext g, double x, double y, double w, int percent, Color color) {
        g.setFill(LINE);
        g.fillRect(x, y, w, BAR_H);
        g.setFill(color);
        g.fillRect(x, y, w * Math.clamp(percent, 0, 100) / 100, BAR_H);
    }

    static void text(GraphicsContext g, String s, Font font, Color color, TextAlignment align, double x, double y, double room) {
        g.setFont(font);
        g.setFill(color);
        g.setTextAlign(align);
        g.fillText(s, x, y, room);
    }

    static Color color(Level level) {
        return switch (level) {
            case PLAIN -> BUSY;
            case FINE -> GREEN;
            case CAREFUL -> AMBER;
            case TOO_MUCH -> RED;
        };
    }
}
