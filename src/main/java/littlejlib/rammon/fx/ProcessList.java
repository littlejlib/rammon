package littlejlib.rammon.fx;

import javafx.beans.property.SimpleObjectProperty;
import javafx.scene.control.*;
import javafx.scene.input.*;
import javafx.scene.layout.*;
import littlejlib.rammon.journal.ProcessInfo;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static littlejlib.rammon.fx.Snapshot.size;

/// Apps by RAM, each opening into its processes. A filter box narrows them as you type; typing anywhere in the window reaches it.
final class ProcessList extends VBox {

    final TextField filter = new TextField();
    final Button back = new Button("← Back");
    final TreeTableView<Row> table = new TreeTableView<>(new TreeItem<>());
    final Set<String> open = new HashSet<>();
    String selectedApp;
    long selectedPid;
    Snapshot shown;
    boolean filling;

    ProcessList(String ownName) {
        getStyleClass().add("list");
        table.setShowRoot(false);
        table.setColumnResizePolicy(TreeTableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        column("App / process", 220, Row::label);
        column("In RAM", 80, r -> size(r.inRam()));
        column(ownName, 80, r -> size(r.committed()));
        column("PID", 60, r -> r.pid() == 0 ? "" : Long.toString(r.pid()));
        VBox.setVgrow(table, Priority.ALWAYS);
        filter.setPromptText("Filter by name or PID: just start typing, Esc clears");
        filter.setTooltip(new Tooltip("Filter (just start typing; Esc clears, Down or Enter goes to the list)"));
        filter.textProperty().addListener((o, was, now) -> { if (shown != null) show(shown); });
        filter.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.DOWN || e.getCode() == KeyCode.ENTER) {
                table.requestFocus();
                e.consume();
            }
        });
        back.setFocusTraversable(false);
        back.setTooltip(new Tooltip("Back to the app (Backspace)"));
        back.setOnAction(e -> {
            up();
            table.requestFocus();
        });
        back.setVisible(false);
        back.setManaged(false);
        HBox.setHgrow(filter, Priority.ALWAYS);
        getChildren().addAll(new HBox(6, filter, back), table);
        table.getSelectionModel().selectedItemProperty().addListener((o, old, item) -> {
            markBack(item);
            if (filling || item == null) return;
            selectedApp = item.getValue().app();
            selectedPid = item.getValue().pid();
        });
    }

    void column(String title, double width, Function<Row, String> text) {
        var c = new TreeTableColumn<Row, String>(title);
        c.setSortable(false);
        c.setPrefWidth(width);
        c.setCellValueFactory(f -> new SimpleObjectProperty<>(text.apply(f.getValue().getValue())));
        table.getColumns().add(c);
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

    /// One level back: from a process row to its app, closed. False when already at the top.
    boolean up() {
        var item = table.getSelectionModel().getSelectedItem();
        if (item == null || item.getParent() == null || item.getParent() == table.getRoot()) return false;
        var parent = item.getParent();
        selectedApp = parent.getValue().app();
        selectedPid = 0;
        parent.setExpanded(false);
        table.getSelectionModel().clearAndSelect(table.getRow(parent));
        return true;
    }

    void markBack(TreeItem<Row> item) {
        var deep = item != null && item.getParent() != null && item.getParent() != table.getRoot();
        back.setVisible(deep);
        back.setManaged(deep);
    }

    void show(Snapshot s) {
        shown = s;
        filling = true;
        var apps = s.apps().entrySet().stream().map(e -> Map.entry(e.getKey(), narrow(typed(), e.getKey(), e.getValue())))
            .filter(e -> !e.getValue().isEmpty())
            .map(e -> app(e.getKey(), e.getValue(), s))
            .sorted(Comparator.comparingLong((TreeItem<Row> i) -> i.getValue().inRam()).reversed()).toList();
        table.getRoot().getChildren().setAll(apps);
        filling = false;
        reselect();
    }

    /// What stays of an app: all of it when its own name matches or nothing was typed, else only the processes whose name or PID matches.
    static List<ProcessInfo> narrow(String typed, String app, List<ProcessInfo> processes) {
        var wanted = typed.trim().toLowerCase();
        if (wanted.isEmpty() || app.toLowerCase().contains(wanted)) return processes;
        return processes.stream().filter(p -> p.name().toLowerCase().contains(wanted) || Long.toString(p.pid()).equals(wanted)).toList();
    }

    TreeItem<Row> app(String name, List<ProcessInfo> processes, Snapshot s) {
        var ram = processes.stream().mapToLong(ProcessInfo::privateWorkingSet).sum();
        var committed = processes.stream().mapToLong(ProcessInfo::privateBytes).sum();
        var single = processes.size() == 1;
        var item = new TreeItem<>(new Row(name, single ? name : name + " (" + processes.size() + ")",
            single ? processes.getFirst().pid() : 0, ram, committed));
        if (single) return item;
        item.getChildren().setAll(processes.stream().sorted(Comparator.comparingLong(ProcessInfo::privateWorkingSet).reversed())
            .map(p -> new TreeItem<>(new Row(name, s.roles().getOrDefault(p.pid(), p.name()), p.pid(), p.privateWorkingSet(), p.privateBytes())))
            .collect(Collectors.toList()));
        item.setExpanded(open.contains(name));
        item.expandedProperty().addListener((o, was, now) -> { if (now) open.add(name); else open.remove(name); });
        return item;
    }

    /// Keeps the same app or process highlighted across a refresh, else the largest.
    void reselect() {
        var rows = table.getExpandedItemCount();
        var at = -1;
        for (var i = 0; i < rows && at < 0; i++) {
            var r = table.getTreeItem(i).getValue();
            if (r.app().equals(selectedApp) && r.pid() == selectedPid) at = i;
        }
        for (var i = 0; i < rows && at < 0; i++) if (table.getTreeItem(i).getValue().app().equals(selectedApp)) at = i;
        if (rows > 0) table.getSelectionModel().clearAndSelect(Math.max(0, at));
    }

    void select(String app) {
        if (shown == null || !shown.apps().containsKey(app) || app.equals(selectedApp)) return;
        selectedApp = app;
        selectedPid = 0;
        reselect();
        table.scrollTo(table.getSelectionModel().getSelectedIndex());
    }

    /// The highlighted row as a target, or null.
    Target target() {
        var item = table.getSelectionModel().getSelectedItem();
        if (item == null || shown == null) return null;
        var row = item.getValue();
        var all = shown.apps().get(row.app());
        if (all == null) return null;
        if (row.pid() == 0) return new Target(row.app(), all, true);
        return all.stream().filter(p -> p.pid() == row.pid()).findFirst()
            .map(p -> new Target(row.app(), List.of(p), all.size() == 1)).orElse(null);
    }
}
