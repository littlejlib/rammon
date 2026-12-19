package littlejlib.rammon.fx;

import javafx.geometry.VPos;
import javafx.scene.canvas.GraphicsContext;
import javafx.scene.paint.Color;
import littlejlib.rammon.pc.*;
import littlejlib.rammon.picture.*;

import java.util.*;

/// Draws a meter's map. What is used fills it from the left like a bar, what is free is at the right.
final class Blocks {

    static final double GAP = 1, NEST_W = 110, NEST_H = 74;

    final GraphicsContext g;
    final Meter meter;
    final String app, chosen;
    final boolean large;
    final List<Hit> hits;
    /// The app or folder one is in; its parts are not named with its name again.
    String around = "";

    /// `app` is lit wherever it appears, `chosen` has the keyboard's frame. A large map shows what is inside the blocks.
    Blocks(GraphicsContext g, Meter meter, String app, String chosen, boolean large, List<Hit> hits) {
        this.g = g;
        this.meter = meter;
        this.app = app;
        this.chosen = chosen;
        this.large = large;
        this.hits = hits;
        g.setTextBaseline(VPos.TOP);
    }

    void withFree(Rect area) {
        var used = area.w() * meter.filled();
        used(meter.parts(), new Rect(area.x(), area.y(), used, area.h()));
        if (meter.free() != null && area.w() - used > 0) block(meter.free(), new Rect(area.x() + used, area.y(), area.w() - used, area.h()), null);
    }

    void used(List<Node> parts, Rect area) {
        if (parts.isEmpty() || area.w() <= 0 || area.h() <= 0) return;
        var at = Squarify.layout(parts, area);
        for (var i = 0; i < at.size(); i++) {
            hits.add(new Hit(at.get(i), meter.id(), parts.get(i).label()));
            block(parts.get(i), at.get(i), null);
        }
    }

    /// `in` is the block around this one, or null. A process inside its app is named by its number alone.
    void block(Node n, Rect r, Node in) {
        if (r.w() < 2 || r.h() < 2) return;
        double x = r.x() + GAP, y = r.y() + GAP, w = Math.max(1, r.w() - 2 * GAP), h = Math.max(1, r.h() - 2 * GAP);
        var lit = in == null && n.label().equals(app);
        g.setFill(lit ? Ink.LIT : Ink.block(n.kind(), in != null));
        g.fillRect(x, y, w, h);
        var nested = large && in == null && n.children().size() > 1 && r.w() > NEST_W && r.h() > NEST_H;
        if (nested) inside(n, new Rect(x + 3, y + Fit.line(13) + 5, w - 6, h - Fit.line(13) - 8));
        if (in == null && n.label().equals(chosen)) frame(Ink.PICK, 3, x, y, w, h);
        else if (lit) frame(Color.WHITE, 2, x, y, w, h);
        else if (n.kind() == Kind.FREE) frame(Ink.FREE_EDGE, 1, x, y, w, h);
        g.setFill(lit ? Ink.ON_LIT : n.kind() == Kind.FREE ? Ink.FREE_TEXT : Color.WHITE);
        var owner = in != null ? in.label() : around;
        var label = !owner.isEmpty() && n.label().startsWith(owner + " ") ? n.label().substring(owner.length() + 1) : n.label();
        if (nested) head(label, meter.unit().amount(n.bytes()), x + 5, y + 2, w - 10);
        else text(label, meter.unit().amount(n.bytes()), x + 5, y + 2, w - 9, h - 2, in == null);
    }

    void inside(Node n, Rect area) {
        var at = Squarify.layout(n.children(), area);
        for (var i = 0; i < at.size(); i++) block(n.children().get(i), at.get(i), n);
    }

    void frame(Color color, double thick, double x, double y, double w, double h) {
        if (w < 2 * thick || h < 2 * thick) return;
        g.setStroke(color);
        g.setLineWidth(thick);
        g.strokeRect(x + thick / 2, y + thick / 2, w - thick, h - thick);
    }

    void head(String name, String amount, double x, double y, double w) {
        var wide = Fit.width(name, 13, true);
        if (wide + 10 + Fit.width(amount, 13, false) > w) {
            text(name, "", x, y, w, Fit.line(13), true);
            return;
        }
        write(name, 13, true, x, y);
        write(amount, 13, false, x + wide + 8, y);
    }

    void text(String name, String amount, double x, double y, double w, double h, boolean bold) {
        var fit = Fit.of(name, w, h, large ? 13 : 12, bold);
        var line = Fit.line(fit.size());
        for (var s : fit.lines()) {
            write(s, fit.size(), bold, x, y);
            y += line;
        }
        if (!fit.lines().isEmpty() && !amount.isEmpty() && h >= (fit.lines().size() + 1) * line && Fit.width(amount, fit.size(), false) <= w) write(amount, fit.size(), false, x, y);
    }

    void write(String s, double size, boolean bold, double x, double y) {
        g.setFont(Ink.font(size, bold));
        g.fillText(s, x, y - 1);
    }
}
