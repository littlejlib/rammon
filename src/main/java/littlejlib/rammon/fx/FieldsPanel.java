package littlejlib.rammon.fx;

import javafx.scene.control.Label;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;

import java.util.*;

import static littlejlib.rammon.fx.AdviceBar.text;

/// F4: which figures the page shows and in which order; in the comparison also which apps.
final class FieldsPanel extends VBox {

    record Line(String id, String title, boolean on) {}

    final PcWindow w;
    String page;
    boolean apps;
    int at;

    FieldsPanel(PcWindow w) {
        super(8);
        this.w = w;
        getStyleClass().add("panel");
        setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        setFocusTraversable(true);
        setVisible(false);
    }

    /// Null for a page that has no figures to choose.
    String pageNow() {
        if (w.apps.isVisible()) return w.apps.comparing ? "compare" : "table";
        return w.view.onDisk() ? null : w.view.open == null ? "all" : w.view.open;
    }

    void open() {
        page = pageNow();
        if (page == null || w.view.pc == null) return;
        apps = false;
        at = 0;
        setVisible(true);
        draw();
        requestFocus();
    }

    void close() {
        setVisible(false);
        if (w.apps.isVisible()) w.apps.scroll.requestFocus();
        else w.maps.requestFocus();
        w.filled = null;
        w.refresh();
    }

    boolean tables() { return page.equals("table") || page.equals("compare"); }

    List<FieldPrefs.Field> fields() {
        var all = tables() ? Figure.of(w.view.pc).stream().map(Figure::id).toList() : w.view.pc.read().columns().stream().map(littlejlib.rammon.pc.Column::id).toList();
        var usual = tables() ? all : w.view.pc.columnsFor(w.view.open);
        return w.prefs.fields(page, usual, all);
    }

    String title(String id) {
        if (tables()) return Figure.of(w.view.pc).stream().filter(f -> f.id().equals(id)).findFirst().orElseThrow().title();
        var c = w.view.pc.column(id);
        return (c.group().isEmpty() ? "" : c.group() + " ") + c.title();
    }

    List<Line> lines(boolean ofApps) {
        if (!ofApps) return fields().stream().map(f -> new Line(f.id(), title(f.id()), f.on())).toList();
        var out = new ArrayList<>(w.apps.rows.stream().map(a -> new Line(a, a, true)).toList());
        w.apps.hidden.forEach(a -> out.add(new Line(a, a, false)));
        return out;
    }

    void draw() {
        var columns = new HBox(24, column("FIGURES", false));
        if (page.equals("compare")) columns.getChildren().add(column("APPS (columns)", true));
        getChildren().setAll(text("Fields and order", "strong"), columns,
            text("Up, Down choose \u00b7 Space shows or hides \u00b7 Left earlier, Right later" + (page.equals("compare") ? " \u00b7 Tab the apps" : "")
                + " \u00b7 F5 default \u00b7 Esc closes", "note"));
    }

    VBox column(String head, boolean ofApps) {
        var box = new VBox(1, text(head, "band"));
        var lines = lines(ofApps);
        for (var i = 0; i < lines.size(); i++) {
            var line = lines.get(i);
            var i2 = i;
            var label = text((line.on() ? "\u2611  " : "\u2610  ") + line.title(), "field-line");
            label.setMinWidth(230);
            if (ofApps == apps && i == at) label.getStyleClass().add("chosen");
            label.setOnMouseClicked(e -> {
                apps = ofApps;
                at = i2;
                toggle();
            });
            Drag.on(label, ofApps ? "app-line" : "field", line.id(), (from, to) -> {
                apps = ofApps;
                var ids = lines(ofApps).stream().map(Line::id).toList();
                at = ids.indexOf(from);
                move(ids.indexOf(to) - at);
            });
            box.getChildren().add(label);
        }
        return box;
    }

    void toggle() {
        var line = lines(apps).get(at);
        if (apps) {
            if (!w.apps.hidden.remove(line.id())) w.apps.hidden.add(line.id());
            w.apps.fill();
        } else {
            var fields = new ArrayList<>(fields());
            fields.set(at, new FieldPrefs.Field(line.id(), !line.on()));
            w.prefs.save(page, fields);
            w.apps.fill();
        }
        draw();
    }

    void move(int step) {
        var size = lines(apps).size();
        var to = Math.clamp(at + step, 0, size - 1);
        if (apps) {
            var names = new ArrayList<>(w.apps.rows);
            if (at >= names.size() || to >= names.size()) return;
            w.apps.order = FieldPrefs.moved(names, at, to);
        } else w.prefs.save(page, FieldPrefs.moved(fields(), at, to));
        at = to;
        w.apps.fill();
        draw();
    }

    void pressed(KeyCode code) {
        var size = lines(apps).size();
        switch (code) {
            case UP -> at = Math.floorMod(at - 1, Math.max(1, size));
            case DOWN -> at = Math.floorMod(at + 1, Math.max(1, size));
            case LEFT -> move(-1);
            case RIGHT -> move(1);
            case SPACE -> { if (size > 0) toggle(); }
            case TAB -> {
                if (page.equals("compare")) {
                    apps = !apps;
                    at = 0;
                }
            }
            case F5 -> {
                w.prefs.reset(page);
                w.apps.hidden.clear();
                w.apps.order.clear();
                w.apps.fill();
            }
            case ESCAPE, ENTER, F4 -> {
                close();
                return;
            }
            default -> { }
        }
        draw();
    }
}
