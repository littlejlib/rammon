package littlejlib.rammon.fx;

import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.*;
import javafx.stage.*;
import littlejlib.rammon.pc.*;

import java.util.*;
import java.util.concurrent.*;
import java.util.function.*;

/// The one window: all maps of the PC, or the focus on one, and beside them one list for everything. Reads only while it is on screen.
public final class PcWindow {

    static final String CSS = "/littlejlib/rammon/fx/pc.css", APPS_CSS = "/littlejlib/rammon/fx/apps.css";
    static final int REFRESH_SECONDS = 2;
    static final double WIDTH = 1180, HEIGHT = 700, GAP = 10, MAPS = 600.0 / 1150;
    /// What the window's own frame takes, so that it fits on a small screen.
    static final double EDGES = 20, TITLE = 45;

    final Host host;
    final Supplier<PcSource> opens;
    final Stage stage = new Stage();
    final View view = new View(path -> folders() == null ? List.of() : folders().parts(path));
    final MapsPane maps = new MapsPane(view, this::refresh);
    final ListPane list = new ListPane();
    final AdviceBar advice = new AdviceBar(() -> { view.toggle(); refresh(); });
    final Legend legend = new Legend();
    final Actions actions;
    final PcKeys keys = new PcKeys(this);
    final PcDisk disk = new PcDisk(this);
    final PcMenu menus = new PcMenu(this);
    final FieldPrefs prefs = FieldPrefs.own();
    final AppsPane apps = new AppsPane(this);
    final FieldsPanel fields = new FieldsPanel(this);
    final ScheduledExecutorService reader = Executors.newSingleThreadScheduledExecutor(Thread.ofPlatform().daemon().name("rammon-read").factory());
    volatile ScheduledFuture<?> ticking;
    volatile PcSource source;
    ListRow chosen;
    /// The figure whose heading was clicked, until another map is chosen; and the map it was clicked in.
    String sort, sortedIn;
    /// What the list was made from; with the same again only the chosen line can have changed.
    List<Object> filled;
    /// What to focus on as soon as the first reading is there.
    String asked;
    public Runnable onHidden = () -> {};
    Consumer<String> onOwnWindow = meter -> {};

    /// `opens` is called off the UI thread each time the window appears; what it gives is closed when the window goes.
    public PcWindow(Host host, Supplier<PcSource> opens) {
        this.host = host;
        this.opens = opens;
        actions = new Actions(host, stage, this::readNow);
        var body = new HBox(GAP, maps, list);
        HBox.setHgrow(list, Priority.ALWAYS);
        maps.prefWidthProperty().bind(body.widthProperty().subtract(GAP).multiply(MAPS));
        maps.setMinWidth(0);
        HBox.setMargin(list, new Insets(2, 0, 0, 0));
        list.setPrefWidth(0);
        var pages = new StackPane(body, apps, fields);
        VBox.setVgrow(pages, Priority.ALWAYS);
        advice.setMinHeight(26);
        advice.setPrefHeight(26);
        var root = new VBox(6, advice, pages, legend);
        advice.table.setOnMouseClicked(e -> tables(!apps.isVisible()));
        actions.revealKey = "";
        root.setPadding(new Insets(8, 10, 7, 10));
        var screen = Screen.getPrimary().getVisualBounds();
        var scene = new Scene(root, Math.min(WIDTH, screen.getWidth() - EDGES), Math.min(HEIGHT, screen.getHeight() - TITLE));
        scene.getStylesheets().addAll(MainWindow.CSS, CSS, APPS_CSS);
        scene.addEventFilter(KeyEvent.KEY_PRESSED, keys::pressed);
        scene.addEventFilter(KeyEvent.KEY_TYPED, e -> {
            if (fields.isVisible()) e.consume();
            else if (apps.isVisible()) apps.typeFrom(e);
            else list.typeFrom(e);
        });
        scene.setOnContextMenuRequested(e -> menus.popup(e.getScreenX(), e.getScreenY()));
        list.onFilter = this::fill;
        list.onSort = id -> { sort = id; sortedIn = view.meter(); fill(); };
        list.onChoose = this::choose;
        stage.setTitle("rammon");
        stage.getIcons().add(WindowIcon.draw());
        stage.setScene(scene);
        stage.setOnHidden(e -> hidden());
    }

    Folders folders() {
        var s = source;
        return s == null ? null : s.folders();
    }

    public boolean showing() { return ticking != null; }

    /// The table of every figure in the place of the maps and the list, the cursor in its filter; or back.
    void tables(boolean on) {
        fields.setVisible(false);
        apps.setVisible(on);
        maps.getParent().setVisible(!on);
        if (on) apps.filter.requestFocus();
        else maps.requestFocus();
        refresh();
    }

    /// `what` is "all", "apps" with or without a filter, "compare", a figure in any of its names, or null for the way it was left.
    public void show(String what) {
        var tabled = what != null && (what.equals("apps") || what.startsWith("apps ") || what.equals("compare"));
        if (what != null && !tabled && apps.isVisible()) tables(false);
        if (tabled) {
            apps.comparing = what.equals("compare");
            if (what.startsWith("apps ")) apps.type(what.substring(5).strip());
        } else if (what != null && what.equals("all")) view.all();
        else asked = what;
        if (view.pc != null) go();
        if (ticking == null) ticking = reader.scheduleWithFixedDelay(this::read, 0, REFRESH_SECONDS, TimeUnit.SECONDS);
        stage.setIconified(false);
        stage.show();
        stage.toFront();
        stage.requestFocus();
        maps.requestFocus();
        if (tabled) tables(true);
        else if (apps.isVisible()) apps.filter.requestFocus();
    }

    void go() {
        if (asked != null) Names.meter(view.pc, asked).ifPresent(m -> view.focus(m.id()));
        asked = null;
        refresh();
    }

    void hidden() {
        if (ticking != null) ticking.cancel(false);
        ticking = null;
        reader.execute(() -> {
            if (ticking != null || source == null) return;
            source.close();
            source = null;
        });
        onHidden.run();
    }

    void readNow() { reader.execute(this::read); }

    void read() {
        if (stage.isIconified()) return;
        try {
            if (source == null) source = opens.get();
            var pc = source.read();
            Platform.runLater(() -> arrived(pc));
        } catch (Throwable t) { t.printStackTrace(); }
    }

    void arrived(Pc pc) {
        view.show(pc);
        advice.show(pc);
        go();
    }

    /// Draws everything again from the view; the only way anything on screen changes.
    void refresh() {
        if (view.pc == null) return;
        advice.mode(view.open != null, apps.isVisible());
        legend.show(keys.acts());
        if (apps.isVisible()) {
            apps.fill();
            return;
        }
        if (view.onDisk()) disk.entered();
        maps.draw();
        fill();
    }

    void fill() {
        if (view.pc == null || menus.showing()) return;
        if (view.onDisk()) {
            filled = null;
            disk.fill();
            return;
        }
        if (!view.meter().equals(sortedIn)) sort = null;
        var by = sort != null ? sort : view.pc.meter(view.meter()).column();
        if (chosen == null || !chosen.app().equals(view.app)) chosen = new ListRow(view.app, "", 0, List.of(), List.of(), List.of(), 0);
        var ids = prefs.shown(view.open == null ? "all" : view.open, view.pc.columnsFor(view.open), view.pc.read().columns().stream().map(littlejlib.rammon.pc.Column::id).toList());
        var now = Arrays.<Object>asList(view.pc.read().at(), view.open, by, list.typed(), ids);
        if (now.equals(filled)) list.choose(chosen);
        else {
            list.columns("App / process", Heading.of(view.pc, view.open, ids), by, view.open != null);
            list.show(Rows.apps(view.pc, ids, by, list.typed(), list.open), chosen);
        }
        filled = now;
        if (maps.isFocused()) list.reveal();
    }

    void choose(ListRow row) {
        if (view.onDisk()) {
            if (row.folder().size() == view.path.size() + 1) view.block = row.folder().getLast();
        } else {
            chosen = row;
            view.app = row.app();
            if (view.open != null && view.path.isEmpty() && view.node().stream().anyMatch(n -> n.label().equals(row.app()))) view.block = row.app();
        }
        maps.draw();
    }
}
