package littlejlib.rammon.pc;

import littlejlib.rammon.card.Level;
import littlejlib.rammon.picture.Node;

import java.util.List;
import java.util.stream.Stream;

/// One half of a pair: the processor's load, a card's memory, the disk's space. `parts` say who uses it, largest first; `free` is what nobody uses,
/// null where there is no such thing. `column` is the figure of the list that belongs to it.
public record Meter(String id, String title, String name, double percent, Level level, String note, String brief, List<Node> parts, Node free,
    Unit unit, String column) {

    /// How much of the whole the parts fill, 0 to 1. The processes of a built-in card can add up to more than the card has, so the parts do not decide.
    public double filled() {
        if (free == null) return 1;
        var used = parts.stream().mapToLong(Node::bytes).sum();
        return unit == Unit.PERCENT || id.endsWith(".memory") ? Math.clamp(percent / 100, 0, 1) : used / (double) Math.max(1, used + free.bytes());
    }

    public Stream<Node> biggest(int n) { return parts.stream().limit(n); }

    public Meter with(List<Node> other) { return new Meter(id, title, name, percent, level, note, brief, other, free, unit, column); }
}
