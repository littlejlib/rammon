package littlejlib.rammon.fx;

import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import littlejlib.rammon.pc.*;

import java.util.*;

import static littlejlib.rammon.fx.AdviceBar.text;

/// The comparison: apps are columns, figures are rows, and a bar in each cell measures it against the biggest of its row.
final class CompareGrid {

    static final double FIGURE = 150, APP = 130, SUM = 100;

    final AppsPane pane;
    final List<AppRow> apps;
    final List<Figure> figures;
    final GridPane grid = new GridPane();

    CompareGrid(AppsPane pane, List<AppRow> apps, List<Figure> figures) {
        this.pane = pane;
        this.apps = apps;
        this.figures = figures;
    }

    Node build() {
        grid.getColumnConstraints().add(new ColumnConstraints(FIGURE));
        for (var i = 0; i < apps.size(); i++) {
            var c = new ColumnConstraints(APP, APP, Double.MAX_VALUE);
            c.setHgrow(Priority.ALWAYS);
            grid.getColumnConstraints().add(c);
        }
        grid.getColumnConstraints().add(new ColumnConstraints(SUM));
        var row = 0;
        grid.add(text("figure \u2193   app \u2192", "note"), 0, row);
        for (var i = 0; i < apps.size(); i++) grid.add(heading(apps.get(i), i), i + 1, row);
        grid.add(text("Sum", "strong"), apps.size() + 1, row);
        var group = "";
        for (var f : figures) {
            if (!f.group().equals(group)) {
                var word = text(group = f.group(), "band");
                word.getStyleClass().add(group.equals(Figure.MEMORY) ? "memory" : group.equals(Figure.GRAPHICS) ? "graphics" : "activity");
                grid.add(word, 0, ++row, apps.size() + 2, 1);
            }
            figure(f, ++row);
        }
        return grid;
    }

    Node heading(AppRow r, int at) {
        var box = new VBox(text(r.app(), "strong"), text(r.processes() + " proc \u00b7 " + AppCards.time(r.runningSeconds()), "note"));
        if (r.trimmed() != null) box.getChildren().add(text("trimmed " + AppCards.CLOCK.format(r.trimmed()) + " \u00b7 RAM reads low", "trimmed"));
        box.getStyleClass().add("app-head");
        box.setStyle("-fx-border-color: " + AppCards.css(AppCards.COLOURS[at % AppCards.COLOURS.length]) + " transparent transparent transparent;");
        if (r.app().equals(pane.selected)) box.getStyleClass().add("chosen");
        box.setOnMouseClicked(e -> {
            pane.scroll.requestFocus();
            pane.choose(r.app());
        });
        Drag.on(box, "app", r.app(), (from, to) -> {
            var names = new ArrayList<>(apps.stream().map(AppRow::app).toList());
            pane.order = FieldPrefs.moved(names, names.indexOf(from), names.indexOf(to));
            pane.fill();
        });
        return box;
    }

    void figure(Figure f, int row) {
        var by = f.id().equals(pane.sort);
        var name = text(f.title() + (by ? " \u25be" : ""), by ? "sorted-by" : "say");
        name.setTooltip(new Tooltip(f.help()));
        name.setMaxWidth(Double.MAX_VALUE);
        Drag.on(name, "figure", f.id(), (from, to) -> {
            var all = Figure.of(pane.w.view.pc).stream().map(Figure::id).toList();
            var fields = pane.w.prefs.fields("compare", all, all);
            var ids = fields.stream().map(FieldPrefs.Field::id).toList();
            pane.w.prefs.save("compare", FieldPrefs.moved(fields, ids.indexOf(from), ids.indexOf(to)));
            pane.fill();
        });
        grid.add(name, 0, row);
        var most = apps.stream().mapToDouble(f::value).max().orElse(0);
        for (var i = 0; i < apps.size(); i++) {
            var v = f.value(apps.get(i));
            var value = text(f.text(v), f.unit().shows(v) ? "figure" : "nothing");
            if (f.unit().shows(v) && v >= most) value.getStyleClass().add("most");
            var fill = new Region();
            fill.setStyle("-fx-background-color: " + AppCards.css(AppCards.COLOURS[i % AppCards.COLOURS.length]) + "; -fx-background-radius: 2;");
            fill.setManaged(false);
            var track = new Pane(fill);
            track.getStyleClass().add("track");
            track.setMinHeight(4);
            track.setMaxHeight(4);
            var share = f.unit().shows(v) ? v / most : 0;
            track.widthProperty().addListener((o, was, now) -> fill.resize(now.doubleValue() * share, 4));
            var cell = new VBox(value, track);
            cell.getStyleClass().add("compare-cell");
            grid.add(cell, i + 1, row);
        }
        var sum = apps.stream().mapToDouble(f::value).sum();
        grid.add(text(f.id().equals(Figure.SHARED) ? "" : f.text(sum), "soft"), apps.size() + 1, row);
    }
}
