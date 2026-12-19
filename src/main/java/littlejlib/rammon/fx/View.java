package littlejlib.rammon.fx;

import littlejlib.rammon.pc.*;
import littlejlib.rammon.picture.Node;

import java.util.*;
import java.util.function.Function;

/// Where the user is in the whole PC: all maps, or the focus on one of them, and how deep in it. No JavaFX here.
final class View {

    /// What the folders are along a path; only the disk's map goes deeper than one reading brings.
    final Function<List<String>, List<Node>> folders;
    final List<String> path = new ArrayList<>();
    Pc pc;
    /// The meter in focus, or null for all maps.
    String open;
    /// The map with the frame when all are shown.
    String framed = Figures.RAM;
    String block = "", app = "";
    List<Node> deep;
    List<String> deepFor;

    View(Function<List<String>, List<Node>> folders) { this.folders = folders; }

    void show(Pc next) {
        pc = next;
        if (open != null && pc.meter(open) == null) all();
        if (pc.meter(framed) == null) framed = Figures.RAM;
        var at = node();
        if (app.isEmpty()) app = pc.meter(Figures.RAM).parts().stream().map(Node::label).filter(pc.apps()::containsKey).findFirst().orElse("");
        if (open != null && !at.isEmpty() && at.stream().noneMatch(n -> n.label().equals(block))) block = at.getFirst().label();
    }

    boolean onDisk() { return Figures.SPACE.equals(open); }

    String meter() { return open == null ? framed : open; }

    /// The blocks on screen in focus. A block that vanished ends the path there.
    List<Node> node() {
        if (open == null) return List.of();
        var at = onDisk() && !path.isEmpty() ? deep() : pc.meter(open).parts();
        for (var i = 0; i < path.size(); i++) {
            var step = path.get(i);
            var next = at.stream().filter(n -> n.label().equals(step)).findFirst();
            if (next.isEmpty()) {
                path.subList(i, path.size()).clear();
                break;
            }
            at = next.get().children();
        }
        return at;
    }

    List<Node> deep() {
        if (!path.equals(deepFor)) {
            deep = folders.apply(List.copyOf(path));
            deepFor = List.copyOf(path);
        }
        return deep;
    }

    /// After a new scan.
    void forget() { deepFor = null; }

    void focus(String meter) {
        open = framed = meter;
        path.clear();
        var at = node();
        block = at.stream().map(Node::label).filter(app::equals).findFirst().orElse(at.isEmpty() ? "" : at.getFirst().label());
    }

    void all() {
        if (open != null) framed = open;
        open = null;
        path.clear();
    }

    void toggle() {
        if (open == null) focus(framed);
        else all();
    }

    /// One step out: of the app or folder, then of the focus. False when there is nothing to leave.
    boolean back() {
        if (!path.isEmpty()) block = path.removeLast();
        else if (open != null) all();
        else return false;
        return true;
    }

    /// Back to the first `depth` steps of the way in; -1 is all maps.
    void to(int depth) {
        if (depth < 0) all();
        else if (depth < path.size()) {
            block = path.get(depth);
            path.subList(depth, path.size()).clear();
        }
    }

    void enter() {
        if (open == null) {
            focus(framed);
            return;
        }
        var into = node().stream().filter(n -> n.label().equals(block)).findFirst().orElse(null);
        if (into == null || into.children().size() < 2 && !onDisk() || into.children().isEmpty()) return;
        path.add(block);
        var inside = node();
        if (!inside.isEmpty()) block = inside.getFirst().label();
    }

    void arrow(int across, int down) {
        if (open == null) frame(across, down);
        else step(across + down);
    }

    void frame(int across, int down) {
        for (var i = 0; i < pc.pairs().size(); i++) {
            var p = pc.pairs().get(i);
            if (!framed.equals(p.load().id()) && !framed.equals(p.memory().id())) continue;
            var right = across == 0 ? framed.equals(p.memory().id()) : across > 0;
            var to = pc.pairs().get(Math.clamp(i + down, 0, pc.pairs().size() - 1));
            framed = right ? to.memory().id() : to.load().id();
            return;
        }
    }

    void step(int by) {
        var at = node();
        if (at.isEmpty()) return;
        var now = 0;
        for (var i = 0; i < at.size(); i++) if (at.get(i).label().equals(block)) now = i + by;
        choose(at.get(Math.floorMod(now, at.size())).label());
    }

    void choose(String label) {
        block = label;
        if (path.isEmpty() && pc.apps().containsKey(label)) app = label;
    }

    /// F7: the graphics cards one after the other, memory before load, the card that can run out first.
    void graphics() {
        var ring = pc.cards().stream().sorted(Comparator.comparing(c -> !c.name().equals("NVIDIA"))).flatMap(c -> java.util.stream.Stream.of(c.memory().id(), c.load().id())).toList();
        if (!ring.isEmpty()) focus(ring.get((ring.indexOf(open) + 1) % ring.size()));
    }

    /// F12: what fills the disk, then who reads and writes.
    void disk() { if (pc.meter(Figures.SPACE) != null) focus(onDisk() ? Figures.DISK : Figures.SPACE); }

    /// The app an action applies to when the map has the keyboard, or null.
    String target() {
        if (open == null) return app;
        if (onDisk()) return null;
        var first = path.isEmpty() ? block : path.getFirst();
        return pc.apps().containsKey(first) ? first : path.size() == 1 && pc.apps().containsKey(block) ? block : null;
    }
}
