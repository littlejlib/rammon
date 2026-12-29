package littlejlib.rammon.fx;

import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import littlejlib.rammon.cleanup.TrimMarks;
import littlejlib.rammon.pc.*;

import java.util.*;
import java.util.regex.PatternSyntaxException;

import static littlejlib.rammon.fx.AdviceBar.text;

/// Every figure of the apps that pass the filter, as a table of cards or compared side by side. It takes the place of the maps and the list.
final class AppsPane extends VBox {

    static final int MOST_CARDS = 30, COMPARE_LEAST = 2, COMPARE_MOST = 8;

    final PcWindow w;
    final TextField filter = new TextField();
    final Label count = text("", "soft"), table = text("Table", "switch"), compare = text("Compare", "switch");
    final VBox said = new VBox(4), body = new VBox(6);
    final ScrollPane scroll = new ScrollPane(body);
    final Label foot = text("", "note");
    final Set<String> open = new HashSet<>(), hidden = new HashSet<>();
    /// The apps of the comparison in the order the user gave them; those not named follow by size.
    List<String> order = new ArrayList<>(), rows = List.of();
    boolean comparing;
    String selected = "", sort = Figures.RAM, good = "";

    AppsPane(PcWindow w) {
        super(8);
        this.w = w;
        filter.setPromptText("Filter apps: just type names, with | between them, for example whatsapp|telegram");
        filter.getStyleClass().add("apps-filter");
        HBox.setHgrow(filter, Priority.ALWAYS);
        table.getStyleClass().add("left");
        compare.getStyleClass().add("right");
        table.setOnMouseClicked(e -> mode(false));
        compare.setOnMouseClicked(e -> mode(true));
        var head = new HBox(filter, count, table, compare);
        head.setAlignment(Pos.CENTER_LEFT);
        HBox.setMargin(count, new javafx.geometry.Insets(0, 12, 0, 10));
        for (var l : List.of(count, table, compare)) l.setMinWidth(Region.USE_PREF_SIZE);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.AS_NEEDED);
        scroll.setFocusTraversable(true);
        VBox.setVgrow(scroll, Priority.ALWAYS);
        foot.setWrapText(true);
        foot.setMinHeight(Region.USE_PREF_SIZE);
        filter.textProperty().addListener((o, was, now) -> fill());
        getChildren().addAll(head, said, scroll, foot);
        setVisible(false);
    }

    String typed() { return filter.getText() == null ? "" : filter.getText(); }

    void mode(boolean compared) {
        comparing = compared;
        scroll.requestFocus();
        w.refresh();
    }

    void type(String text) {
        filter.setText(text);
        filter.positionCaret(text.length());
    }

    /// A printable key typed anywhere in this view lands in the filter box.
    void typeFrom(KeyEvent e) {
        var c = e.getCharacter();
        if (filter.isFocused() || c.isEmpty() || Character.isISOControl(c.charAt(0))) return;
        filter.requestFocus();
        type(typed() + c);
        e.consume();
    }

    void fill() {
        var pc = w.view.pc;
        if (pc == null || !isVisible() || w.menus.showing()) return;
        String problem = null;
        AppFilter f = null;
        try {
            if (!typed().isBlank()) f = AppFilter.of(typed());
            good = typed().isBlank() ? "" : typed();
        }
        catch (PatternSyntaxException e) {
            problem = e.getDescription();
            good = valid(good);
            if (!good.isEmpty()) f = AppFilter.of(good);
        }
        var apps = AppTable.of(pc, f, TrimMarks.since(TrimMarks.file(), pc.read().at().minus(AppTable.LATELY)));
        var figures = Figure.of(pc);
        said(apps, f != null, problem);
        count.setText(apps.rows().size() + " of " + apps.of() + " apps");
        table.getStyleClass().remove("on");
        compare.getStyleClass().remove("on");
        (comparing ? compare : table).getStyleClass().add("on");
        var by = figures.stream().filter(x -> x.id().equals(sort)).findFirst().orElse(figures.getFirst());
        var sorted = apps.rows().stream().sorted(Comparator.comparingDouble(by::value).reversed()).toList();
        if (comparing) compared(pc, sorted, f != null, figures);
        else {
            var shown = sorted.subList(0, Math.min(MOST_CARDS, sorted.size()));
            rows = shown.stream().map(AppRow::app).toList();
            if (!rows.contains(selected)) selected = rows.isEmpty() ? "" : rows.getFirst();
            body.getChildren().setAll(new AppCards(this, pc, apps, shown, shownFigures("table", figures), by).all(f != null));
        }
        foot.setText(AppTable.EXPLAINED.replace("COMMITTED", "Committed").replace("NOT IN RAM", "Not in RAM")
            + " Windows does not say how much of each app is compressed (all apps together: " + Unit.MEMORY.amount(apps.compressedStore()) + ").");
    }

    static String valid(String expression) {
        try {
            if (!expression.isEmpty()) AppFilter.of(expression);
            return expression;
        } catch (PatternSyntaxException e) { return ""; }
    }

    void said(AppTable apps, boolean filtered, String problem) {
        said.getChildren().clear();
        filter.pseudoClassStateChanged(javafx.css.PseudoClass.getPseudoClass("wrong"), problem != null);
        if (problem != null) said.getChildren().add(text("Not a complete expression: " + problem + (good.isEmpty() ? "" : ".   Still showing: " + good), "wrong"));
        if (!apps.unmatched().isEmpty()) said.getChildren().add(text("nothing matches: " + String.join(", ", apps.unmatched().stream()
            .map(u -> apps.near().containsKey(u) ? u + "  (did you mean " + apps.near().get(u) + "?)" : u).toList()), "missed"));
        if (!filtered || apps.rows().size() < 2) return;
        var ram = w.view.pc.at(Figures.RAM);
        var committed = w.view.pc.at(Figures.COMMITTED);
        var most = apps.rows().getFirst();
        said.getChildren().add(text("Of these " + apps.rows().size() + ", " + most.app() + " costs this PC the most: "
            + share(most.values()[ram], apps.sum().values()[ram]) + " of their RAM and " + share(most.values()[committed], apps.sum().values()[committed])
            + " of what is committed.", "say"));
    }

    static String share(double part, double whole) { return Math.round(100 * part / Math.max(1, whole)) + "%"; }

    List<Figure> shownFigures(String page, List<Figure> all) {
        var ids = all.stream().map(Figure::id).toList();
        return w.prefs.shown(page, ids, ids).stream().map(id -> all.get(ids.indexOf(id))).toList();
    }

    void compared(Pc pc, List<AppRow> sorted, boolean filtered, List<Figure> figures) {
        var fit = filtered && sorted.size() >= COMPARE_LEAST && sorted.size() <= COMPARE_MOST;
        if (!fit) {
            rows = List.of();
            var say = !filtered ? "Type which apps to compare, for example  whatsapp|telegram" : sorted.size() > COMPARE_MOST
                ? sorted.size() + " apps match. Compare holds " + COMPARE_MOST + " at most: type more of the names."
                : "Compare needs at least two apps: add another name after a |";
            var box = new VBox(6, text(say, "say"), text("F2 goes to the table", "soft"));
            box.setAlignment(Pos.CENTER);
            box.getStyleClass().add("apps-empty");
            body.getChildren().setAll(box);
            return;
        }
        var apps = ordered(sorted).stream().filter(r -> !hidden.contains(r.app())).toList();
        rows = apps.stream().map(AppRow::app).toList();
        if (!rows.contains(selected)) selected = rows.isEmpty() ? "" : rows.getFirst();
        body.getChildren().setAll(new CompareGrid(this, apps, shownFigures("compare", figures)).build());
    }

    List<AppRow> ordered(List<AppRow> sorted) {
        return sorted.stream().sorted(Comparator.comparingInt((AppRow r) -> order.contains(r.app()) ? order.indexOf(r.app()) : order.size())).toList();
    }

    void choose(String app) {
        selected = app;
        fill();
    }

    void toggle(String app) {
        if (!open.remove(app)) open.add(app);
        choose(app);
    }

    /// Left and Right move the sort to the figure before or after.
    void sortBy(int step) {
        var shown = shownFigures(comparing ? "compare" : "table", Figure.of(w.view.pc));
        if (shown.isEmpty()) return;
        var at = shown.stream().map(Figure::id).toList().indexOf(sort);
        sort = shown.get(Math.floorMod(at + step, shown.size())).id();
        order.clear();
        fill();
    }

    void move(int step) {
        if (rows.isEmpty()) return;
        choose(rows.get(Math.clamp(rows.indexOf(selected) + step, 0, rows.size() - 1)));
        var share = rows.size() < 2 ? 0 : rows.indexOf(selected) / (double) (rows.size() - 1);
        if (!comparing) Platform.runLater(() -> scroll.setVvalue(share));
    }

    /// False leaves the key to whoever has the focus.
    boolean pressed(KeyCode code) {
        var typing = filter.isFocused();
        switch (code) {
            case F2 -> mode(!comparing);
            case DOWN -> { if (typing) scroll.requestFocus(); else if (comparing) return false; else move(1); }
            case UP -> { if (typing || comparing) return false; else move(-1); }
            case LEFT, RIGHT -> {
                if (typing) return false;
                if (comparing) move(code == KeyCode.LEFT ? -1 : 1);
                else sortBy(code == KeyCode.LEFT ? -1 : 1);
            }
            case ENTER -> {
                if (typing) scroll.requestFocus();
                else if (!comparing && !selected.isEmpty()) toggle(selected);
            }
            case BACK_SPACE -> {
                if (typing || typed().isEmpty()) return false;
                type(typed().substring(0, typed().length() - 1));
            }
            case TAB -> { if (typing) scroll.requestFocus(); else filter.requestFocus(); }
            default -> { return false; }
        }
        return true;
    }
}
