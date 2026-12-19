package littlejlib.rammon.fx;

import javafx.geometry.VPos;
import javafx.scene.canvas.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import javafx.scene.text.*;
import littlejlib.rammon.picture.*;

import java.util.*;
import java.util.function.Consumer;

import static littlejlib.rammon.fx.Snapshot.size;

/// The tree map of installed RAM. Arrows choose, Enter zooms in, Backspace goes back.
final class MapPane extends Region {

    final Canvas canvas = new Canvas();
    final List<String> path = new ArrayList<>();
    List<Node> blocks = List.of();
    List<Rect> rects = List.of();
    Node root;
    String selected = "";
    Consumer<String> onApp = app -> {};
    Runnable onPath = () -> {};
    /// How a block's size is written: bytes for memory, a share for the processor.
    java.util.function.LongFunction<String> amount = Snapshot::size;

    MapPane() {
        getChildren().add(canvas);
        setMinSize(200, 150);
        setFocusTraversable(true);
        focusedProperty().addListener((o, a, b) -> draw());
        setOnMousePressed(this::press);
        setOnKeyPressed(this::key);
    }

    @Override protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        draw();
    }

    void show(Node tree) {
        root = tree;
        draw();
    }

    /// The zoomed block; a block that vanished ends the path there.
    Node current() {
        var node = root;
        for (var i = 0; i < path.size(); i++) {
            var next = child(node, path.get(i));
            if (next == null) {
                path.subList(i, path.size()).clear();
                break;
            }
            node = next;
        }
        return node;
    }

    static Node child(Node parent, String label) {
        return parent.children().stream().filter(c -> c.label().equals(label)).findFirst().orElse(null);
    }

    /// The app the highlight is in: the block itself, or the app zoomed into.
    String app() {
        var apps = path.indexOf("Apps");
        if (apps < 0) return path.isEmpty() ? null : selected;
        var rest = path.subList(apps + 1, path.size());
        if (rest.isEmpty()) return selected;
        return rest.getFirst().endsWith("small apps") ? (rest.size() > 1 ? rest.get(1) : selected) : rest.getFirst();
    }

    void draw() {
        var g = canvas.getGraphicsContext2D();
        g.clearRect(0, 0, getWidth(), getHeight());
        if (root == null) return;
        var node = current();
        onPath.run();
        blocks = node.children();
        if (blocks.isEmpty()) return;
        if (child(node, selected) == null) selected = blocks.getFirst().label();
        var top = path.isEmpty() ? 0 : 22;
        g.setTextBaseline(VPos.TOP);
        g.setFont(Font.font("Segoe UI", FontWeight.BOLD, 13));
        g.setFill(Color.web("#eeeeee"));
        if (top > 0) g.fillText(String.join("  >  ", path) + "   " + amount.apply(node.bytes()), 4, 2);
        rects = Squarify.layout(blocks, new Rect(0, top, getWidth(), getHeight() - top));
        for (var i = 0; i < rects.size(); i++) block(g, blocks.get(i), rects.get(i));
    }

    void block(GraphicsContext g, Node n, Rect r) {
        g.setFill(Color.web(n.kind().color));
        g.fillRect(r.x(), r.y(), r.w(), r.h());
        var chosen = n.label().equals(selected);
        g.setStroke(chosen ? Color.web("#e8c547") : Color.web("#111318"));
        g.setLineWidth(chosen && isFocused() ? 3 : 1);
        g.strokeRect(r.x() + 1, r.y() + 1, r.w() - 2, r.h() - 2);
        if (r.w() < 40 || r.h() < 18) return;
        var nested = !n.children().isEmpty() && r.w() > 90 && r.h() > 70;
        g.save();
        g.beginPath();
        g.rect(r.x(), r.y(), r.w() - 3, r.h() - 2);
        g.clip();
        g.setFill(Color.WHITE);
        g.fillText(n.label() + (nested ? "   " + amount.apply(n.bytes()) : ""), r.x() + 6, r.y() + 4);
        if (!nested) g.fillText(amount.apply(n.bytes()), r.x() + 6, r.y() + 20);
        g.restore();
        if (nested) inside(g, n, new Rect(r.x() + 4, r.y() + 24, r.w() - 8, r.h() - 28));
    }

    /// A group's own parts, so the large ones are visible without zooming in.
    void inside(GraphicsContext g, Node group, Rect area) {
        var parts = Squarify.layout(group.children(), area);
        for (var i = 0; i < parts.size(); i++) {
            var r = parts.get(i);
            var n = group.children().get(i);
            g.setStroke(Color.web("#111318"));
            g.setLineWidth(1);
            g.setFill(Color.web(n.kind().color).darker());
            g.fillRect(r.x(), r.y(), r.w(), r.h());
            g.strokeRect(r.x(), r.y(), r.w(), r.h());
            if (r.w() < 48 || r.h() < 34) continue;
            g.save();
            g.beginPath();
            g.rect(r.x(), r.y(), r.w() - 3, r.h() - 2);
            g.clip();
            g.setFill(Color.WHITE);
            g.fillText(n.label(), r.x() + 4, r.y() + 2);
            g.fillText(amount.apply(n.bytes()), r.x() + 4, r.y() + 18);
            g.restore();
        }
    }

    void press(MouseEvent e) {
        requestFocus();
        for (var i = 0; i < rects.size(); i++) {
            var r = rects.get(i);
            if (e.getX() < r.x() || e.getX() >= r.x() + r.w() || e.getY() < r.y() || e.getY() >= r.y() + r.h()) continue;
            choose(blocks.get(i).label());
            if (e.getClickCount() == 2) zoom();
            return;
        }
    }

    void choose(String label) {
        selected = label;
        draw();
        var app = app();
        if (app != null) onApp.accept(app);
    }

    void zoom() {
        var target = child(current(), selected);
        if (target == null || target.children().isEmpty()) return;
        path.add(selected);
        choose(target.children().getFirst().label());
    }

    /// One level out. False at the top.
    boolean back() {
        if (path.isEmpty()) return false;
        selected = path.removeLast();
        draw();
        return true;
    }

    /// Out to the first `depth` steps of the path (0 = all of RAM), keeping the step left behind highlighted.
    void to(int depth) {
        if (depth < 0 || depth >= path.size()) return;
        selected = path.get(depth);
        path.subList(depth, path.size()).clear();
        draw();
    }

    void move(int by) {
        if (blocks.isEmpty()) return;
        var at = 0;
        for (var i = 0; i < blocks.size(); i++) if (blocks.get(i).label().equals(selected)) at = i + by;
        choose(blocks.get(Math.floorMod(at, blocks.size())).label());
    }

    void key(KeyEvent e) {
        switch (e.getCode()) {
            case RIGHT, DOWN -> move(1);
            case LEFT, UP -> move(-1);
            case ENTER -> zoom();
            case BACK_SPACE -> back();
            case HOME -> to(0);
            default -> { return; }
        }
        e.consume();
    }
}
