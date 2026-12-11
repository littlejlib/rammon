package littlejlib.rammon.fx;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import littlejlib.rammon.cli.Disk;
import littlejlib.rammon.disk.DiskStore;
import littlejlib.rammon.disk.Scans;
import littlejlib.rammon.disk.TreeBuilder;
import littlejlib.rammon.journal.Journal;
import littlejlib.rammon.picture.Kind;
import littlejlib.rammon.picture.Node;
import littlejlib.rammon.win.WinProcessActions;

import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;

/// The disk map: a saved scan of a volume as a tree map, drilled into one folder at a time. Back goes up, then out of the zoom.
final class DiskWindow {

    static final int SHOWN = 30, DEPTH = 3;
    static final Path VOLUME = Path.of("C:\\");

    final Stage stage = new Stage();
    final MapPane map = new MapPane();
    final Label where = new Label(), status = new Label();
    final Button back = new Button("← Back"), explorer = new Button("Open in Explorer"), copy = new Button("Copy path"), rescan = new Button("Rescan");
    final Scans scans = new Scans(Journal.defaultDir().resolve("disk"));
    final ArrayDeque<Integer> up = new ArrayDeque<>();
    DiskStore store;
    int base;
    boolean busy;

    DiskWindow() {
        back.setFocusTraversable(false);
        back.setTooltip(new Tooltip("Back one level (Backspace)"));
        back.setOnAction(e -> goBack());
        explorer.setOnAction(e -> reveal());
        copy.setOnAction(e -> copyPath());
        rescan.setOnAction(e -> scan(true));
        for (var b : List.of(explorer, copy, rescan)) b.setFocusTraversable(false);
        var bar = new HBox(8, back, where, spacer(), explorer, copy, rescan);
        bar.setAlignment(Pos.CENTER_LEFT);
        VBox.setVgrow(map, Priority.ALWAYS);
        var keys = new Label("Arrows choose · Enter or double-click opens a folder · Backspace back · F4 Explorer · F10 copy path · F5 rescan · Esc hides");
        keys.getStyleClass().add("keys");
        var root = new VBox(8, bar, map, status, keys);
        root.setPadding(new Insets(10));
        var scene = new Scene(root, 1100, 700);
        scene.getStylesheets().add(MainWindow.CSS);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::key);
        map.onPath = () -> Platform.runLater(this::pathChanged);
        stage.setTitle("rammon disk map");
        stage.getIcons().add(WindowIcon.draw());
        stage.setScene(scene);
        stage.setOnHidden(e -> close());
    }

    static Region spacer() {
        var s = new Region();
        HBox.setHgrow(s, Priority.ALWAYS);
        return s;
    }

    void show() {
        stage.show();
        stage.toFront();
        if (store == null) load();
    }

    /// The newest saved scan of the volume, or a first scan in the background.
    void load() {
        try {
            var saved = scans.covering(VOLUME);
            if (saved.isPresent()) open(saved.get().file());
            else scan(false);
        } catch (Exception e) { status.setText("Cannot read the saved scans: " + e.getMessage()); }
    }

    void scan(boolean force) {
        if (busy) return;
        busy = true;
        status.setText("Scanning " + VOLUME + " (no elevation: some Windows folders will show as not readable) ...");
        Thread.ofPlatform().daemon().start(() -> {
            try {
                var file = scans.scan(VOLUME, n -> Platform.runLater(() -> status.setText("Scanning " + VOLUME + ": " + n + " files ...")));
                Platform.runLater(() -> { busy = false; open(file); });
            } catch (Exception e) {
                Platform.runLater(() -> { busy = false; status.setText("Scan failed: " + e.getMessage()); });
            }
        });
    }

    void open(Path file) {
        try {
            var old = store;
            store = DiskStore.open(file);
            if (old != null) old.close();
            up.clear();
            map.path.clear();
            rebase(0);
            var i = store.info();
            status.setText(Disk.size(store.allocated(0)) + " on disk of " + Disk.size(i.volumeTotal()) + " (" + Disk.size(i.volumeFree()) + " free), "
                + i.files() + " files, scanned in " + i.durationMillis() / 1000 + " s" + (i.unreadable() > 0 ? ", " + i.unreadable() + " places need elevation" : ""));
        } catch (Exception e) { status.setText("Cannot open the scan: " + e.getMessage()); }
    }

    void rebase(int index) {
        base = index;
        map.path.clear();
        map.selected = "";
        map.show(node(index, DEPTH));
        where.setText(store.path(index));
    }

    /// A folder down to `depth` levels; the biggest entries are named, the rest are one block, so a block is exactly its parts.
    Node node(int i, int depth) {
        var kids = new ArrayList<Node>();
        if (store.isDir(i) && depth > 0) {
            var first = store.firstChild(i);
            long shown = 0;
            var n = store.childCount(i);
            for (var c = first; first >= 0 && c < first + Math.min(n, SHOWN); c++) {
                var k = node(c, depth - 1);
                if (k.bytes() <= 0) continue;
                kids.add(k);
                shown += k.bytes();
            }
            var rest = store.allocated(i) - shown;
            if (rest > 0 && kids.size() > 0) kids.add(Node.leaf("(" + Math.max(1, n - kids.size()) + " smaller items)", rest, Kind.RESERVED, ""));
            else if (rest > 0) kids.add(Node.leaf("(contents)", rest, Kind.RESERVED, ""));
        }
        var flags = store.flags(i);
        var kind = (flags & TreeBuilder.WINDOWS_OWNED) != 0 ? Kind.WINDOWS : (flags & (TreeBuilder.REPARSE | TreeBuilder.UNREADABLE)) != 0 ? Kind.RESERVED
            : store.isDir(i) ? Kind.APPS : Kind.CACHE;
        var name = i == base ? store.path(i) : store.name(i);
        return new Node(name, store.allocated(i), kind, "", kids);
    }

    /// Zooming into a folder re-roots the picture there, so it always has fresh levels below it.
    void pathChanged() {
        if (store == null || map.path.isEmpty()) return;
        var step = map.path.getFirst();
        var at = childNamed(base, step);
        if (at < 0 || !store.isDir(at)) return;
        up.push(base);
        rebase(at);
    }

    int childNamed(int dir, String name) {
        var first = store.firstChild(dir);
        for (var c = first; first >= 0 && c < first + store.childCount(dir) && c < first + SHOWN; c++) if (store.name(c).equals(name)) return c;
        return -1;
    }

    void goBack() {
        if (!map.back() && !up.isEmpty()) rebase(up.pop());
        map.requestFocus();
    }

    /// The entry highlighted, or the folder shown when nothing is.
    String chosen() {
        if (store == null) return null;
        var at = map.selected.isEmpty() ? -1 : childNamed(base, map.selected);
        return store.path(at < 0 ? base : at);
    }

    void reveal() {
        var p = chosen();
        if (p != null) WinProcessActions.reveal(p);
    }

    void copyPath() {
        var p = chosen();
        if (p == null) return;
        var c = new ClipboardContent();
        c.putString(p);
        Clipboard.getSystemClipboard().setContent(c);
    }

    void key(KeyEvent e) {
        switch (e.getCode()) {
            case BACK_SPACE -> goBack();
            case F4 -> reveal();
            case F10 -> copyPath();
            case F5 -> scan(true);
            case ESCAPE -> stage.hide();
            default -> { return; }
        }
        e.consume();
    }

    void close() {
        if (store != null) store.close();
        store = null;
    }
}
