package littlejlib.rammon.fx;

import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import littlejlib.rammon.card.Level;

/// Writes on a canvas along a base line; every call returns where the next word may start.
record Pen(GraphicsContext g) {

    double say(double x, double base, String s, double size, boolean bold, Color color) {
        g.setTextBaseline(VPos.BASELINE);
        g.setFont(Ink.font(size, bold));
        g.setFill(color);
        g.fillText(s, x, base);
        return x + Fit.width(s, size, bold);
    }

    void right(double x, double base, String s, double size, boolean bold, Color color) { say(x - Fit.width(s, size, bold), base, s, size, bold, color); }

    static double wide(String s, double size, Level level) { return Fit.width(s, size, true) + (level == Level.TOO_MUCH ? 12 : 0); }

    /// A figure in the colour of its level; too much is white on a red block, seen without being read.
    double figure(double x, double base, String s, double size, Level level) {
        if (level != Level.TOO_MUCH) return say(x, base, s, size, true, Ink.of(level));
        g.setFill(Ink.ALARM);
        g.fillRoundRect(x, base - size, wide(s, size, level), size * 1.4, 8, 8);
        return say(x + 6, base, s, size, true, Color.WHITE) + 6;
    }

    /// The key that leads there, drawn as a key cap that ends at `right`.
    void key(double right, double base, String key) {
        var w = Fit.width(key, 10.5, false) + 8;
        g.setStroke(Ink.TRACK);
        g.setLineWidth(1);
        g.strokeRoundRect(right - w + 0.5, base - 11.5, w - 1, 15, 5, 5);
        say(right - w + 4, base, key, 10.5, false, Ink.DIM);
    }

    void bar(double x, double y, double w, double h, double percent, Color color) {
        g.setFill(Ink.TRACK);
        g.fillRect(x, y, w, h);
        g.setFill(color);
        g.fillRect(x, y, w * Math.clamp(percent, 0, 100) / 100, h);
    }

    void box(double x, double y, double w, double h, Color fill, Color edge, double thick) {
        g.setFill(fill);
        g.fillRect(x, y, w, h);
        g.setStroke(edge);
        g.setLineWidth(thick);
        g.strokeRect(x + thick / 2, y + thick / 2, w - thick, h - thick);
    }
}
