package littlejlib.rammon.fx;

import javafx.beans.property.SimpleObjectProperty;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;

import java.util.*;
import java.util.function.Consumer;

/// The right half of the window: one list for everything. Typing anywhere filters it, a click on a heading sorts it.
final class ListPane extends VBox {

    static final double ROW = 24, NAME_ALL = 0.265, NAME_FOCUS = 0.30, PID = 50, SCROLL = 18;
    /// With more columns than this a heading has no room for the arrow; its colour says enough.
    static final int ARROWS = 4;
    /// Narrower than this a figure cannot be read; with more columns than fit, the list scrolls sideways.
    static final double NARROWEST = 44;

    final TextField filter = new TextField();
    final TreeTableView<ListRow> table = new TreeTableView<>(new TreeItem<>());
    final Set<String> open = new HashSet<>();
    Consumer<ListRow> onChoose = r -> {};
    Consumer<String> onSort = id -> {};
    Runnable onFilter = () -> {};
    List<Heading> headings = List.of();
    String sorted;
    boolean filling, numbers;

    ListPane() {
        super(4);
        setMinSize(0, 0);
        table.setShowRoot(false);
        table.setFixedCellSize(ROW);
        table.setPlaceholder(new Label(""));
        table.widthProperty().addListener((o, was, now) -> widths());
        VBox.setVgrow(table, Priority.ALWAYS);
        filter.textProperty().addListener((o, was, now) -> onFilter.run());
        filter.setOnKeyPressed(e -> {
            if (e.getCode() != KeyCode.DOWN && e.getCode() != KeyCode.ENTER) return;
            table.requestFocus();
            e.consume();
        });
        getChildren().addAll(filter, table);
        table.getSelectionModel().selectedItemProperty().addListener((o, old, item) -> { if (!filling && item != null) onChoose.accept(item.getValue()); });
    }

    String typed() { return filter.getText() == null ? "" : filter.getText(); }

    void type(String text) { filter.setText(text); }

    /// A printable key typed anywhere in the window lands in the filter box.
    void typeFrom(KeyEvent e) {
        var c = e.getCharacter();
        if (filter.isFocused() || c.isEmpty() || Character.isISOControl(c.charAt(0)) || c.equals(" ") && typed().isEmpty()) return;
        filter.requestFocus();
        filter.setText(typed() + c);
        filter.positionCaret(typed().length());
        e.consume();
    }

    ListRow selected() {
        var item = table.getSelectionModel().getSelectedItem();
        return item == null ? null : item.getValue();
    }

    /// New lines; the chosen line stays chosen, by process, else by app or folder.
    void show(List<TreeItem<ListRow>> rows, ListRow chosen) {
        filling = true;
        table.getRoot().getChildren().setAll(rows);
        choose(chosen);
    }

    void choose(ListRow chosen) {
        filling = true;
        var at = chosen == null ? -1 : find(chosen);
        if (at >= 0) table.getSelectionModel().clearAndSelect(at);
        else table.getSelectionModel().clearSelection();
        filling = false;
    }

    int find(ListRow wanted) {
        var app = -1;
        for (var i = 0; i < table.getExpandedItemCount(); i++) {
            var r = table.getTreeItem(i).getValue();
            if (!r.app().equals(wanted.app()) || !r.folder().equals(wanted.folder())) continue;
            if (r.pid() == wanted.pid()) return i;
            if (app < 0) app = i;
        }
        return app;
    }

    void reveal() {
        var at = table.getSelectionModel().getSelectedIndex();
        if (at >= 0) table.scrollTo(Math.max(0, at - 3));
    }

    void columns(String first, List<Heading> now, String sort, boolean pids) {
        if (now.equals(headings) && Objects.equals(sort, sorted) && pids == numbers && !table.getColumns().isEmpty()) return;
        headings = now;
        sorted = sort;
        numbers = pids;
        var all = new ArrayList<TreeTableColumn<ListRow, ?>>();
        var name = new TreeTableColumn<ListRow, ListRow>();
        name.setGraphic(heading(first, "", "left"));
        filter.setPromptText("Filter by " + (first.equals("Folder") ? "folder name" : "name or PID") + ": just start typing, Esc clears");
        name.setCellValueFactory(f -> new SimpleObjectProperty<>(f.getValue().getValue()));
        name.setCellFactory(c -> new NameCell());
        all.add(name);
        TreeTableColumn<ListRow, ?> group = null;
        for (var i = 0; i < now.size(); i++) {
            var h = now.get(i);
            var c = figure(h, i, h.sorts() == null ? i == 0 : h.sorts().equals(sort));
            if (h.group().isEmpty()) {
                all.add(c);
                continue;
            }
            if (group == null || !h.group().equals(group.getUserData())) {
                group = new TreeTableColumn<ListRow, Object>();
                group.setUserData(h.group());
                group.setGraphic(heading(h.group(), "", "group"));
                group.setSortable(false);
                all.add(group);
            }
            group.getColumns().add(c);
        }
        if (pids) {
            var pid = new TreeTableColumn<ListRow, String>();
            pid.setGraphic(heading("PID", "The number Windows gave the process", "right"));
            pid.setCellValueFactory(f -> new SimpleObjectProperty<>(f.getValue().getValue().pid() == 0 ? "" : Long.toString(f.getValue().getValue().pid())));
            pid.getStyleClass().add("pid");
            all.add(pid);
        }
        all.forEach(c -> c.setSortable(false));
        table.getColumns().setAll(all);
        widths();
    }

    TreeTableColumn<ListRow, ListRow> figure(Heading h, int at, boolean by) {
        var c = new TreeTableColumn<ListRow, ListRow>();
        var title = heading((by && headings.size() <= ARROWS ? "\u25be " : "") + h.title(), h.help() + (h.sorts() == null ? "" : ". Click to sort by it."), by ? "by" : "right");
        if (h.sorts() != null) title.setOnMouseClicked(e -> onSort.accept(h.sorts()));
        c.setGraphic(title);
        c.setSortable(false);
        c.setReorderable(false);
        c.setCellValueFactory(f -> new SimpleObjectProperty<>(f.getValue().getValue()));
        c.setCellFactory(x -> new FigureCell(at, by));
        return c;
    }

    static Label heading(String text, String help, String style) {
        var l = new Label(text);
        l.getStyleClass().addAll("heading", style);
        l.setMaxWidth(Double.MAX_VALUE);
        l.setAlignment(style.equals("left") ? Pos.CENTER_LEFT : style.equals("group") ? Pos.CENTER : Pos.CENTER_RIGHT);
        if (!help.isEmpty()) l.setTooltip(new Tooltip(help));
        return l;
    }

    /// The name takes its share, the figures share the rest equally.
    void widths() {
        var room = table.getWidth() - SCROLL;
        if (room <= 0 || headings.isEmpty()) return;
        var name = room * (numbers ? NAME_FOCUS : NAME_ALL);
        var each = Math.max(NARROWEST, (room - name - (numbers ? PID : 0)) / headings.size());
        for (var i = 0; i < table.getColumns().size(); i++) {
            var c = table.getColumns().get(i);
            if (i == 0) c.setPrefWidth(name);
            else if (!c.getColumns().isEmpty()) c.getColumns().forEach(k -> k.setPrefWidth(each));
            else c.setPrefWidth(numbers && i == table.getColumns().size() - 1 ? PID : each);
        }
    }
}
