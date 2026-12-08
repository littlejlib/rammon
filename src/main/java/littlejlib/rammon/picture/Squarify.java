package littlejlib.rammon.picture;

import java.util.ArrayList;
import java.util.List;

/** Squarified treemap layout (Bruls, Huizing, van Wijk). Nodes come sorted, largest first. */
public final class Squarify {

    public static List<Rect> layout(List<Node> nodes, Rect area) {
        var total = nodes.stream().mapToLong(Node::bytes).sum();
        var out = new ArrayList<Rect>(nodes.size());
        var free = area;
        var scale = area.w() * area.h() / total;
        var from = 0;
        while (from < nodes.size()) {
            var side = Math.min(free.w(), free.h());
            var to = from + 1;
            while (to < nodes.size() && worst(nodes.subList(from, to + 1), scale, side) <= worst(nodes.subList(from, to), scale, side)) to++;
            free = place(nodes.subList(from, to), scale, free, out);
            from = to;
        }
        return out;
    }

    static double worst(List<Node> row, double scale, double side) {
        var sum = row.stream().mapToLong(Node::bytes).sum() * scale;
        var max = row.getFirst().bytes() * scale;
        var min = row.getLast().bytes() * scale;
        return Math.max(side * side * max / (sum * sum), sum * sum / (side * side * min));
    }

    /** Lays one row along the shorter side and returns what is left. */
    static Rect place(List<Node> row, double scale, Rect free, List<Rect> out) {
        var area = row.stream().mapToLong(Node::bytes).sum() * scale;
        var wide = free.w() >= free.h();
        var thick = area / (wide ? free.h() : free.w());
        var at = wide ? free.y() : free.x();
        for (var n : row) {
            var length = n.bytes() * scale / thick;
            out.add(wide ? new Rect(free.x(), at, thick, length) : new Rect(at, free.y(), length, thick));
            at += length;
        }
        return wide ? new Rect(free.x() + thick, free.y(), free.w() - thick, free.h())
            : new Rect(free.x(), free.y() + thick, free.w(), free.h() - thick);
    }
}
