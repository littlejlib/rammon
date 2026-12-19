package littlejlib.rammon.fx;

import littlejlib.rammon.pc.*;
import littlejlib.rammon.picture.*;

import java.util.*;

/// One map large: the card's figures on top to go across, the way in (the buttons of `MapsPane`), a bar that says how full, a map that says who.
final class FocusMap {

    static final double STRIP = 72, STEPS = 80, BAR = 116, BAR_H = 24, MAP = 146, GAP = 6;

    static void draw(Pen pen, View view, String busy, double w, double h, boolean keyboard, List<Hit> hits) {
        strip(pen, view, w, hits);
        var m = view.pc.meter(view.open);
        var parts = view.node();
        if (view.path.isEmpty()) bar(pen, m, w);
        else {
            var sum = parts.stream().mapToLong(Node::bytes).sum();
            var x = pen.say(2, BAR + 17, view.path.getLast(), 13, true, Ink.TEXT);
            pen.say(x + 10, BAR + 17, m.unit().amount(sum) + ", " + parts.size() + (parts.size() == 1 ? " part" : " parts"), 13, false, Ink.TEXT);
        }
        var foot = view.open.equals(Figures.RAM) ? 32 : 20;
        var blocks = new Blocks(pen.g(), m, view.path.isEmpty() ? view.app : null, keyboard ? view.block : null, true, hits);
        if (!view.path.isEmpty()) blocks.around = view.path.getLast();
        blocks.used(parts, new Rect(0, MAP, w, h - MAP - foot));
        foot(pen, view.pc, view.open, busy, w, h - foot + 6);
    }

    static void strip(Pen pen, View view, double w, List<Hit> hits) {
        var pairs = view.pc.pairs();
        var wide = (w - GAP * (pairs.size() - 1)) / pairs.size();
        var x = 0.0;
        for (var p : pairs) {
            pen.box(x, 0, wide, STRIP, Ink.PANEL, Ink.EDGE, 1);
            pen.say(x + 7, 16, p.name(), 13, true, Ink.TEXT);
            if (p.celsius() >= 0) {
                var heat = p.celsius() + " \u00b0C";
                pen.figure(x + wide - 6 - Pen.wide(heat, 13, p.heat()), 16, heat, 13, p.heat());
            }
            half(pen, view, p.load(), x + 1, (wide - 2) / 2, hits);
            half(pen, view, p.memory(), x + wide / 2, (wide - 2) / 2, hits);
            x += wide + GAP;
        }
    }

    static void half(Pen pen, View view, Meter m, double x, double w, List<Hit> hits) {
        var on = m.id().equals(view.open);
        if (on) {
            pen.g().setFill(Ink.CHOSEN);
            pen.g().fillRect(x, 22, w, 49);
            pen.g().setFill(Ink.PICK);
            pen.g().fillRect(x, 68, w, 3);
        }
        hits.add(new Hit(new Rect(x, 22, w, 49), m.id(), null));
        var title = m.title().equals("Memory") ? "Mem" : m.title();
        pen.figure(pen.say(x + 6, 38, title + " ", 12, false, on ? Ink.TEXT : Ink.DIM), 38, Math.round(m.percent()) + "%", m.level() == littlejlib.rammon.card.Level.TOO_MUCH ? 12.5 : 14, m.level());
        pen.bar(x + 6, 45, w - 12, 4, m.percent(), Ink.bar(m.level()));
        var brief = Fit.of(m.brief(), w - 10, 14, 11, false);
        if (!brief.lines().isEmpty()) pen.say(x + 6, 63, brief.lines().getFirst(), brief.size(), false, Ink.SOFT);
    }

    /// True to scale: what apps, Windows and cached files take, and what is free.
    static void bar(Pen pen, Meter m, double w) {
        var kinds = new LinkedHashMap<Kind, Long>();
        for (var k : List.of(Kind.APPS, Kind.WINDOWS, Kind.SHARED, Kind.CACHE, Kind.RESERVED)) {
            var sum = m.parts().stream().filter(n -> n.kind() == k).mapToLong(Node::bytes).sum();
            if (sum > 0) kinds.put(k, sum);
        }
        var all = kinds.values().stream().mapToLong(v -> v).sum();
        var x = 0.0;
        for (var e : kinds.entrySet()) {
            var wide = w * m.filled() * e.getValue() / Math.max(1, all);
            piece(pen, m, e.getKey(), word(e.getKey(), m), e.getValue(), x, wide);
            x += wide;
        }
        if (m.free() != null) piece(pen, m, Kind.FREE, m.free().label(), m.free().bytes(), x, w - x);
    }

    static void piece(Pen pen, Meter m, Kind kind, String word, long amount, double x, double wide) {
        if (wide < 2) return;
        pen.box(x + 1, BAR, wide - 2, BAR_H, Ink.block(kind, false), kind == Kind.FREE ? Ink.FREE_EDGE : Ink.block(kind, false), 1);
        var full = word + " " + m.unit().amount(amount);
        var text = Fit.width(full, 12, false) + 12 <= wide ? full : m.unit().cell(m.unit() == Unit.PERCENT ? amount / 100.0 : amount);
        if (Fit.width(text, 12, false) + 8 <= wide) pen.say(x + 6, BAR + 16.5, text, 12, false, kind == Kind.FREE ? Ink.FREE_TEXT : javafx.scene.paint.Color.WHITE);
    }

    static String word(Kind kind, Meter m) {
        return switch (kind) {
            case WINDOWS -> "Windows";
            case SHARED -> "Shared";
            case CACHE -> "Cached files";
            case RESERVED -> "Other";
            default -> m.id().equals(Figures.SPACE) ? "Folders" : "Apps";
        };
    }

    static void foot(Pen pen, Pc pc, String open, String busy, double w, double y) {
        if (open.equals(Figures.RAM)) {
            var swap = pc.read().swap();
            var ram = pc.read().ram();
            pen.say(2, y + 12, String.format(Locale.ROOT, "Page file (on disk, not RAM): used %.1f of %.1f GB  \u00b7  Committed %.1f of %.1f GB", gb(swap.used()), gb(swap.total()),
                gb(ram.committed()), gb(ram.commitLimit())), 12.5, false, Ink.TEXT);
            pen.bar(0, y + 19, w, 5, 100.0 * swap.used() / Math.max(1, swap.total()), Ink.BUSY);
            return;
        }
        pen.say(2, y + 11, switch (open) {
            case Figures.CPU -> "100% is the whole processor: " + pc.read().processors() + " logical processors.";
            case Figures.DISK -> "Every file, pipe and network transfer an app makes is counted, not only the disk.";
            case Figures.SPACE -> busy;
            default -> open.endsWith(".memory") ? "Only what is held on the card itself. What it borrowed from RAM is in the list." : "Each app counts with its busiest kind of work, as in Task Manager.";
        }, 12.5, false, Ink.DIM);
    }

    static double gb(long bytes) { return bytes / (double) (1L << 30); }
}
