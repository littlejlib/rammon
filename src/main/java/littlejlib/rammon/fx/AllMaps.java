package littlejlib.rammon.fx;

import littlejlib.rammon.pc.*;
import littlejlib.rammon.picture.Rect;

import java.util.List;

/// Every map at once: the taskbar card grown large. One row for each pair, load on the left, memory on the right.
final class AllMaps {

    static final double NAME = 78, GAP = 6, HEAD = 20, CELL_HEAD = 27;

    static void draw(Pen pen, View view, double w, double h, boolean keyboard, List<Hit> hits) {
        var cell = (w - NAME - GAP) / 2;
        pen.say(pen.say(NAME, 12, "Load", 12.5, true, Ink.TEXT), 12, ": who keeps it busy", 12.5, false, Ink.DIM);
        pen.say(pen.say(NAME + cell + GAP, 12, "Memory", 12.5, true, Ink.TEXT), 12, ": who fills it", 12.5, false, Ink.DIM);
        var pairs = view.pc.pairs();
        var all = pairs.stream().mapToDouble(AllMaps::weight).sum();
        var y = HEAD;
        for (var p : pairs) {
            var tall = (h - HEAD - GAP * (pairs.size() - 1)) * weight(p) / all;
            pen.say(0, y + 18, p.name(), 16, true, Ink.TEXT);
            if (p.celsius() >= 0) pen.figure(0, y + 41, p.celsius() + " \u00b0C", 16, p.heat());
            cell(pen, view, p.load(), new Rect(NAME, y, cell, tall), keyboard, hits);
            cell(pen, view, p.memory(), new Rect(NAME + cell + GAP, y, cell, tall), keyboard, hits);
            y += tall + GAP;
        }
    }

    /// The PC's own row is the tallest, then the card that can run out of memory.
    static double weight(Pair p) { return p.load().id().equals(Figures.CPU) ? 1.6 : p.name().equals("NVIDIA") ? 1.15 : p.load().id().equals(Figures.DISK) ? 0.9 : 0.85; }

    static void cell(Pen pen, View view, Meter m, Rect r, boolean keyboard, List<Hit> hits) {
        var framed = m.id().equals(view.framed);
        pen.box(r.x(), r.y(), r.w(), r.h(), Ink.PANEL, framed ? Ink.PICK : Ink.EDGE, framed ? keyboard ? 3 : 1.5 : 1);
        hits.add(new Hit(r, m.id(), null));
        var base = r.y() + 19;
        var key = key(m);
        var x = pen.figure(pen.say(r.x() + 8, base, m.title() + " ", 13, false, Ink.TEXT), base, Math.round(m.percent()) + "%", 15, m.level());
        var room = r.x() + r.w() - x - 14 - (key.isEmpty() ? 0 : 34);
        var note = Fit.width(m.note(), 13, false) <= room ? m.note() : Fit.width(m.brief(), 13, false) <= room ? m.brief() : "";
        pen.say(x + 8, base, note, 13, false, Ink.SOFT);
        if (!key.isEmpty()) pen.key(r.x() + r.w() - 6, base, key);
        new Blocks(pen.g(), m, view.app, null, false, hits).withFree(new Rect(r.x() + 4, r.y() + CELL_HEAD, r.w() - 8, r.h() - CELL_HEAD - 4));
    }

    /// The key that leads straight to a map; the other graphics maps follow with F7 again.
    static String key(Meter m) {
        return switch (m.id()) {
            case Figures.CPU -> "F1";
            case Figures.RAM -> "F3";
            case Figures.SPACE -> "F12";
            case "nvidia.memory" -> "F7";
            default -> "";
        };
    }
}
