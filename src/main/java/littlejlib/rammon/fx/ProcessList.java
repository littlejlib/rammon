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

/// Apps by RAM, each opening into its processes. Typing searches.
final class ProcessList extends VBox {

    final Label search = new Label();
    final TreeTableView<Row> table = new TreeTableView<>(new TreeItem<>());
    final Set<String> open = new HashSet<>();
    String typed = "", selectedApp;
    long selectedPid;
    Snapshot shown;
    boolean filling;

    ProcessList() {
        getStyleClass().add("list");
        table.setShowRoot(false);
        table.setColumnResizePolicy(TreeTableView.CONSTRAINED_RESIZE_POLICY_FLEX_LAST_COLUMN);
        column("App / process", 220, Row::label);
        column("In RAM", 80, r -> size(r.inRam()));
        column("Committed", 80, r -> size(r.committed()));
        column("PID", 60, r -> r.pid() == 0 ? "" : Long.toString(r.pid()));
        VBox.setVgrow(table, Priority.ALWAYS);
        getChildren().addAll(search, table);
        table.addEventFilter(KeyEvent.KEY_TYPED, this::type);
        table.getSelectionModel().selectedItemProperty().addListener((o, old, item) -> {
            if (filling || item == null) return;
            selectedApp = item.getValue().app();
            selectedPid = item.getValue().pid();
        });
        type("");
    }

    void column(String title, double width, Function<Row, String> text) {
        var c = new TreeTableColumn<Row, String>(title);
        c.setSortable(false);
        c.setPrefWidth(width);
        c.setCellValueFactory(f -> new SimpleObjectProperty<>(text.apply(f.getValue().getValue())));
        table.getColumns().add(c);
    }

    void type(KeyEvent e) {
        var c = e.getCharacter();
        if (c.isEmpty() || Character.isISOControl(c.charAt(0)) || c.equals(" ") && typed.isEmpty()) return;
        type(typed + c);
        e.consume();
    }

    void type(String text) {
        typed = text;
        search.setText(text.isEmpty() ? "Type to search" : "Search: " + text);
        if (shown != null) show(shown);
    }

    void show(Snapshot s) {
        shown = s;
        filling = true;
        var apps = s.apps().entrySet().stream().filter(e -> matches(e.getKey(), e.getValue()))
            .map(e -> app(e.getKey(), e.getValue(), s))
            .sorted(Comparator.comparingLong((TreeItem<Row> i) -> i.getValue().inRam()).reversed()).toList();
        table.getRoot().getChildren().setAll(apps);
        filling = false;
        reselect();
    }

    boolean matches(String app, List<ProcessInfo> processes) {
        var wanted = typed.toLowerCase();
        return app.toLowerCase().contains(wanted)
            || processes.stream().anyMatch(p -> p.name().toLowerCase().contains(wanted) || Long.toString(p.pid()).equals(wanted));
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
