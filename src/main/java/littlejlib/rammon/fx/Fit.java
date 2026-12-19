package littlejlib.rammon.fx;

import javafx.scene.text.Text;

import java.util.*;

/// A name that fits its block: whole, on two lines, a little smaller, or shortened with an ellipsis. No lines when not even that fits.
record Fit(double size, List<String> lines) {

    static final int KEPT = 4000, SHORTEST = 3;
    static final Map<String, Double> WIDTHS = new HashMap<>();
    static final Fit NOTHING = new Fit(12, List.of());

    /// Height of a line of this size.
    static double line(double size) { return size + 3; }

    static double width(String s, double size, boolean bold) {
        if (WIDTHS.size() > KEPT) WIDTHS.clear();
        return WIDTHS.computeIfAbsent(size + (bold ? "b" : "n") + s, k -> {
            var t = new Text(s);
            t.setFont(Ink.font(size, bold));
            return t.getLayoutBounds().getWidth();
        });
    }

    static Fit of(String name, double w, double h, double size, boolean bold) {
        for (var px = size; px >= size - 2; px--) {
            if (h < line(px)) continue;
            if (width(name, px, bold) <= w) return new Fit(px, List.of(name));
            if (h >= 2 * line(px)) for (var i = 1; i < name.length(); i++) {
                if (name.charAt(i - 1) != ' ' && name.charAt(i - 1) != '-') continue;
                var a = name.substring(0, i).strip();
                var b = name.substring(i);
                if (width(a, px, bold) <= w && width(b, px, bold) <= w) return new Fit(px, List.of(a, b));
            }
        }
        var px = size - 2;
        if (h >= line(px)) for (var n = name.length() - 1; n >= SHORTEST; n--) {
            var cut = name.substring(0, n) + "\u2026";
            if (width(cut, px, bold) <= w) return new Fit(px, List.of(cut));
        }
        return NOTHING;
    }
}
