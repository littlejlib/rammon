package littlejlib.rammon.fx;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.scene.paint.Color;
import littlejlib.rammon.journal.ProcessInfo;
import littlejlib.rammon.pc.*;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static littlejlib.rammon.fx.AdviceBar.text;

/// The table: one card for each app, its figures in blocks that wrap as a whole, and the sum under them.
final class AppCards {

    static final double NAME = 180, CELL = 98, SHOWN_PROCESSES = 8;
    static final Color[] COLOURS = {Color.web("#4ea1ff"), Color.web("#b48cff"), Color.web("#4fd1a5"), Color.web("#ff9f5a"), Color.web("#f27bb0"), Color.web("#8fd14f"),
        Color.web("#5fd3e6"), Color.web("#d9c25a")};
    static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

    final AppsPane pane;
    final Pc pc;
    final AppTable apps;
    final List<AppRow> rows;
    final List<Figure> figures;
    final Figure sorted;

    AppCards(AppsPane pane, Pc pc, AppTable apps, List<AppRow> rows, List<Figure> figures, Figure sorted) {
        this.pane = pane;
        this.pc = pc;
        this.apps = apps;
        this.rows = rows;
        this.figures = figures;
        this.sorted = sorted;
    }

    List<Node> all(boolean filtered) {
        var out = new ArrayList<Node>();
        for (var i = 0; i < rows.size(); i++) out.add(card(rows.get(i), COLOURS[i % COLOURS.length]));
        if (filtered && rows.size() > 1) out.add(sum());
        if (rows.size() < apps.rows().size()) out.add(text("The " + rows.size() + " biggest of " + apps.rows().size() + " are shown: type to narrow.", "soft"));
        return out;
    }

    Node card(AppRow r, Color colour) {
        var open = pane.open.contains(r.app());
        var dot = new Region();
        dot.setMinSize(9, 9);
        dot.setMaxSize(9, 9);
        dot.setStyle("-fx-background-radius: 2; -fx-background-color: " + css(colour));
        var title = new HBox(6, text(open ? "\u25be" : "\u25b8", "soft"), dot, text(r.app(), "strong"));
        title.setAlignment(Pos.CENTER_LEFT);
        var name = new VBox(3, title, text(r.processes() + (r.processes() == 1 ? " process" : " processes") + " \u00b7 running " + time(r.runningSeconds()), "note"), bar(r, colour));
        if (r.trimmed() != null) name.getChildren().add(text("trimmed " + CLOCK.format(r.trimmed()) + " \u00b7 RAM reads low", "trimmed"));
        var line = line(name, r, false);
        var card = new VBox(6, line);
        card.getStyleClass().add("card");
        if (r.app().equals(pane.selected)) card.getStyleClass().add("chosen");
        if (open) card.getChildren().add(processes(r.app()));
        card.setOnMouseClicked(e -> {
            pane.scroll.requestFocus();
            if (e.getClickCount() == 2) pane.toggle(r.app());
            else pane.choose(r.app());
        });
        return card;
    }

    HBox line(VBox name, AppRow r, boolean sum) {
        name.setMinWidth(NAME);
        name.setPrefWidth(NAME);
        name.setMaxWidth(NAME);
        var blocks = new FlowPane(14, 8);
        blocks.setMinWidth(0);
        var groups = new LinkedHashMap<String, List<Figure>>();
        figures.forEach(f -> groups.computeIfAbsent(f.group(), g -> new ArrayList<>()).add(f));
        groups.forEach((group, some) -> blocks.getChildren().add(block(group, some, r, sum)));
        HBox.setHgrow(blocks, Priority.ALWAYS);
        return new HBox(10, name, blocks);
    }

    /// Four figures to a row, every block as wide as four, so that a figure stays under the same figure from card to card.
    Node block(String group, List<Figure> some, AppRow r, boolean sum) {
        var grid = new GridPane(0, 2);
        for (var i = 0; i < some.size(); i++) {
            var f = some.get(i);
            var v = f.value(r);
            var by = f == sorted || f.id().equals(sorted.id());
            var label = text(f.title() + (by ? " \u25be" : ""), by ? "sorted-by" : "note");
            label.setTooltip(new Tooltip(f.help()));
            var notAdded = sum && f.id().equals(Figure.SHARED);
            var value = text(notAdded ? "not added" : f.text(v), notAdded || !f.unit().shows(v) ? "nothing" : "figure");
            if (!sum && rows.size() > 1 && f.unit().shows(v) && v >= rows.stream().mapToDouble(f::value).max().orElse(0)) value.getStyleClass().add("most");
            var cell = new VBox(label, value);
            cell.setMinWidth(CELL);
            cell.setPrefWidth(CELL);
            grid.add(cell, i % 4, i / 4);
        }
        var box = new VBox(2, text(group, "band"), grid);
        box.getStyleClass().addAll("block", group.equals(Figure.MEMORY) ? "memory" : group.equals(Figure.GRAPHICS) ? "graphics" : "activity");
        box.setMinWidth(4 * CELL + 10);
        return box;
    }

    /// RAM solid and what is not in RAM faded, on the same scale for every app.
    Node bar(AppRow r, Color colour) {
        var ram = pc.at(Figures.RAM);
        var most = rows.stream().mapToDouble(x -> x.values()[ram] + x.notInRam()).max().orElse(1);
        var wide = NAME - 20;
        var solid = part(wide * r.values()[ram] / Math.max(1, most), css(colour));
        var faded = part(wide * r.notInRam() / Math.max(1, most), css(colour) + "4d");
        var box = new HBox(solid, faded);
        box.getStyleClass().add("track");
        box.setMaxWidth(wide);
        Tooltip.install(box, new Tooltip("Solid: in RAM. Faded: committed but not in RAM."));
        return box;
    }

    static Region part(double width, String colour) {
        var r = new Region();
        r.setMinSize(width, 6);
        r.setMaxSize(width, 6);
        r.setStyle("-fx-background-color: " + colour);
        return r;
    }

    Node sum() {
        var s = apps.sum();
        var name = new VBox(3, text("Sum of " + rows.size(), "strong"), text(s.processes() + " processes", "note"));
        var line = line(name, s, true);
        line.getStyleClass().add("sum");
        return line;
    }

    Node processes(String app) {
        var box = new VBox(1);
        var all = pc.apps().get(app).stream().sorted(Comparator.comparingLong(ProcessInfo::privateWorkingSet).reversed()).toList();
        for (var p : all.subList(0, (int) Math.min(SHOWN_PROCESSES, all.size()))) {
            var role = pc.read().roles().getOrDefault(p.pid(), p.name());
            var line = new HBox(text((role.equals(app) ? p.name() : role) + " " + p.pid(), "say"), text("RAM " + Unit.MEMORY.amount(p.privateWorkingSet()), "say"),
                text("committed " + Unit.MEMORY.amount(p.privateBytes()), "soft"));
            for (var n : line.getChildren()) ((Label) n).setMinWidth(220);
            box.getChildren().add(line);
        }
        if (all.size() > SHOWN_PROCESSES) box.getChildren().add(text((all.size() - (int) SHOWN_PROCESSES) + " more processes", "soft"));
        VBox.setMargin(box, new javafx.geometry.Insets(0, 0, 0, NAME + 10));
        return box;
    }

    static String time(long s) {
        return s >= 86400 ? s / 86400 + "d " + s % 86400 / 3600 + "h" : s >= 3600 ? String.format("%dh %02dm", s / 3600, s % 3600 / 60) : s / 60 + "m";
    }

    static String css(Color c) { return String.format("#%02x%02x%02x", Math.round(c.getRed() * 255), Math.round(c.getGreen() * 255), Math.round(c.getBlue() * 255)); }
}
