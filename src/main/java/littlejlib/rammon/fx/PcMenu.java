package littlejlib.rammon.fx;

import javafx.scene.control.*;

import java.util.List;
import java.util.regex.Pattern;

/// What an action applies to, and the menu that names the actions with their keys.
final class PcMenu {

    final PcWindow w;
    ContextMenu menu;

    PcMenu(PcWindow w) { this.w = w; }

    boolean showing() { return menu != null && menu.isShowing(); }

    /// The app or process chosen in the half that has the keyboard, or null.
    Target target() {
        var v = w.view;
        if (v.pc == null) return null;
        if (w.apps.isVisible()) {
            var chosen = v.pc.apps().get(w.apps.selected);
            return chosen == null || w.apps.rows.isEmpty() ? null : new Target(w.apps.selected, chosen, true);
        }
        if (v.onDisk()) return null;
        var row = w.maps.isFocused() ? null : w.list.selected();
        var app = row == null ? v.target() : row.app();
        var all = app == null ? null : v.pc.apps().get(app);
        if (all == null) return null;
        var pid = row != null ? row.pid() : v.path.size() == 1 && v.block.matches(Pattern.quote(app) + " \\d+") ? Long.parseLong(v.block.substring(app.length() + 1)) : 0;
        if (pid == 0) return new Target(app, all, true);
        return all.stream().filter(p -> p.pid() == pid).findFirst().map(p -> new Target(app, List.of(p), all.size() == 1)).orElse(null);
    }

    Target whole(Target t) { return new Target(t.app(), w.view.pc.apps().getOrDefault(t.app(), t.processes()), true); }

    void popup(double x, double y) {
        if (w.view.pc == null) return;
        if (menu != null) menu.hide();
        var t = target();
        menu = t != null ? w.actions.menu(t, whole(t)) : new ContextMenu();
        if (t != null) menu.getItems().addAll(0, List.of(title(t.wholeApp() ? t.app() : t.title()), new SeparatorMenuItem()));
        if (w.view.onDisk()) menu.getItems().addAll(Actions.item("Open in Explorer", "F4", w.disk::reveal), Actions.item("Copy path", "F10", w.disk::copy));
        if (!menu.getItems().isEmpty()) menu.getItems().add(new SeparatorMenuItem());
        menu.getItems().add(Actions.item("Open this map in its own window", "", () -> w.onOwnWindow.accept(w.view.meter())));
        menu.show(w.stage, x, y);
    }

    static MenuItem title(String text) {
        var item = new MenuItem();
        var name = new Label(text);
        name.getStyleClass().add("strong");
        item.setGraphic(name);
        item.setDisable(true);
        item.getStyleClass().add("title");
        return item;
    }
}
