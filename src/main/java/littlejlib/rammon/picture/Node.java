package littlejlib.rammon.picture;

import java.util.Comparator;
import java.util.List;

/** One block of the picture; a block with children is exactly their sum. The data model, free of any drawing. */
public record Node(String label, long bytes, Kind kind, String note, List<Node> children) {

    public static Node leaf(String label, long bytes, Kind kind, String note) {
        return new Node(label, Math.max(0, bytes), kind, note, List.of());
    }

    public static Node group(String label, Kind kind, String note, List<Node> children) {
        var sorted = children.stream().filter(c -> c.bytes() > 0).sorted(Comparator.comparingLong(Node::bytes).reversed()).toList();
        return new Node(label, sorted.stream().mapToLong(Node::bytes).sum(), kind, note, sorted);
    }
}
