package littlejlib.rammon.fx;

import javafx.application.Platform;
import javafx.geometry.*;
import javafx.scene.Scene;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import javafx.stage.Stage;
import littlejlib.rammon.picture.Kind;
import littlejlib.rammon.picture.Node;

import java.util.concurrent.*;

import static littlejlib.rammon.fx.Snapshot.size;

/// One view: the map on the left, the process list on the right. Reads only while it is on screen.
final class MainWindow {

    static final String CSS = "/littlejlib/rammon/fx/rammon.css";
    static final int REFRESH_SECONDS = 3;

    final Stage stage = new Stage();
    final Label free = new Label(), figures = new Label(), swapText = new Label();
    final ProgressBar swapBar = new ProgressBar(0);
    final MapPane map = new MapPane();
    final ProcessList list = new ProcessList();
    final VBox swap = new VBox(2, swapText, swapBar);
    final Actions actions = new Actions(stage, this::refresh);
    final ScheduledExecutorService reader = Executors.newSingleThreadScheduledExecutor(r -> {
        var t = new Thread(r, "rammon-read");
        t.setDaemon(true);
        return t;
    });
    volatile ScheduledFuture<?> ticking;
    ContextMenu menu;
    Runnable onHidden = () -> {};

    MainWindow() {
        free.getStyleClass().add("free");
        var header = new HBox(14, free, figures);
        header.setAlignment(Pos.CENTER_RIGHT);
        swapBar.setMaxWidth(Double.MAX_VALUE);
        var left = new VBox(8, map, swap);
        VBox.setVgrow(map, Priority.ALWAYS);
        var split = new SplitPane(left, list);
        split.setDividerPositions(0.6);
        var keys = new Label("Tab map/list · Arrows choose · Enter opens · Backspace back · Menu key actions · Del end · "
            + "F8 end app · F6 trim · F4 location · F9 properties · F10 copy · S page file (on map) · F5 refresh · Esc hides");
        keys.getStyleClass().add("keys");
        keys.setWrapText(true);
        var root = new VBox(8, header, split, keys);
        root.setPadding(new Insets(10));
        VBox.setVgrow(split, Priority.ALWAYS);
        var scene = new Scene(root, 1180, 700);
        scene.getStylesheets().add(CSS);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, this::key);
        scene.setOnContextMenuRequested(e -> popup(e.getScreenX(), e.getScreenY()));
        scene.addEventFilter(MouseEvent.MOUSE_PRESSED, e -> { if (menu != null) menu.hide(); });
        map.onApp = list::select;
        stage.setTitle("rammon");
        stage.getIcons().add(WindowIcon.draw());
        stage.setScene(scene);
        stage.setOnHidden(e -> {
            if (ticking != null) ticking.cancel(false);
            ticking = null;
            onHidden.run();
        });
    }

    void show() {
        if (ticking == null) ticking = reader.scheduleWithFixedDelay(this::read, 0, REFRESH_SECONDS, TimeUnit.SECONDS);
        stage.setIconified(false);
        stage.show();
        stage.toFront();
        stage.requestFocus();
        list.table.requestFocus();
    }

    void refresh() { reader.execute(this::read); }

    void read() {
        try {
            var s = Snapshot.take();
            Platform.runLater(() -> show(s));
        } catch (Throwable t) { t.printStackTrace(); }
    }

    void show(Snapshot s) {
        var m = s.stats();
        var empty = s.tree().children().stream().filter(n -> n.kind() == Kind.FREE).mapToLong(Node::bytes).sum();
        free.setText("Free " + size(empty) + " (available " + size(m.available()) + ")");
        figures.setText("In use " + size(m.used()) + " of " + size(m.total()) + "  ·  Page file " + size(s.swap().used()) + " of "
            + size(s.swap().total()) + "  ·  Committed " + size(m.committed()) + " of " + size(m.commitLimit()));
        swapText.setText("Page file (on disk, not RAM): used " + size(s.swap().used()) + ", free " + size(s.swap().total() - s.swap().used()));
        swapBar.setProgress(s.swap().total() == 0 ? 0 : s.swap().used() / (double) s.swap().total());
        map.show(s.tree());
        if (menu == null || !menu.isShowing()) list.show(s);
    }

    /// The target of the part that has the keyboard.
    Target target() {
        if (!map.isFocused()) return list.target();
        var app = map.app();
        var all = app == null || list.shown == null ? null : list.shown.apps().get(app);
        return all == null ? null : new Target(app, all, true);
    }

    Target whole(Target t) { return new Target(t.app(), list.shown.apps().getOrDefault(t.app(), t.processes()), true); }

    void popup(double x, double y) {
        var t = target();
        if (t == null) return;
        if (menu != null) menu.hide();
        menu = actions.menu(t, whole(t));
        menu.show(stage, x, y);
    }

    void key(KeyEvent e) {
        var code = e.getCode();
        if (code == KeyCode.TAB) {
            if (map.isFocused()) list.table.requestFocus();
            else map.requestFocus();
        } else if (code == KeyCode.ESCAPE) {
            if (menu != null && menu.isShowing()) menu.hide();
            else if (!list.typed.isEmpty()) list.type("");
            else stage.hide();
        } else if (code == KeyCode.BACK_SPACE && !map.isFocused()) {
            if (!list.typed.isEmpty()) list.type(list.typed.substring(0, list.typed.length() - 1));
        } else if (code == KeyCode.F5) refresh();
        else if (code == KeyCode.S && map.isFocused()) {
            swap.setVisible(!swap.isVisible());
            swap.setManaged(swap.isVisible());
        } else if (code == KeyCode.CONTEXT_MENU) {
            var at = (map.isFocused() ? map : list.table).localToScreen(40, 60);
            popup(at.getX(), at.getY());
        } else if (!act(code)) return;
        e.consume();
    }

    boolean act(KeyCode code) {
        var t = target();
        if (t == null) return false;
        switch (code) {
            case DELETE -> actions.end(t);
            case F8 -> actions.end(whole(t));
            case F6 -> actions.trim(t);
            case F4 -> actions.location(t);
            case F9 -> actions.properties(t);
            case F10 -> Actions.copy(t);
            default -> { return false; }
        }
        return true;
    }
}
