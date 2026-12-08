package littlejlib.rammon.web.page;

import littlejlib.rammon.picture.Node;

import java.util.ArrayList;
import java.util.List;

/** Where the user is: the path of labels zoomed into, and the highlighted child. Labels survive a refresh. */
final class State {

    Node root;
    final List<String> path = new ArrayList<>();
    String selected = "";
    boolean paused;
    String status = "loading…";

    /** The chain from the whole of RAM down to the zoomed block; a block that vanished ends the chain. */
    List<Node> chain() {
        var chain = new ArrayList<Node>();
        if (root == null) return chain;
        chain.add(root);
        for (var label : path) {
            var next = child(chain.getLast(), label);
            if (next == null) break;
            chain.add(next);
        }
        while (path.size() > chain.size() - 1) path.removeLast();
        return chain;
    }

    static Node child(Node parent, String label) {
        return parent.children().stream().filter(c -> c.label().equals(label)).findFirst().orElse(null);
    }

    Node current() { return chain().getLast(); }

    void zoom(String label) {
        var target = child(current(), label);
        if (target == null) return;
        selected = label;
        if (target.children().isEmpty()) return;
        path.add(label);
        selected = target.children().getFirst().label();
    }

    void out(int levels) {
        for (var i = 0; i < levels && !path.isEmpty(); i++) selected = path.removeLast();
    }

    void move(int by) {
        if (root == null) return;
        var children = current().children();
        if (children.isEmpty()) return;
        var at = 0;
        for (var i = 0; i < children.size(); i++) if (children.get(i).label().equals(selected)) at = i + by;
        selected = children.get(Math.floorMod(at, children.size())).label();
    }
}
