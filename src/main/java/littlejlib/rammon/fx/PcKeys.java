package littlejlib.rammon.fx;

import javafx.scene.input.*;

import java.util.*;
import java.util.function.Consumer;

import static javafx.scene.input.KeyCode.*;

/// The window's keys. Letters and digits belong to the filter, F-keys act without a modifier, arrows, Enter and Backspace move.
final class PcKeys {

    final PcWindow w;

    PcKeys(PcWindow w) { this.w = w; }

    List<Act> acts() {
        var v = w.view;
        var out = new ArrayList<Act>();
        if (w.apps.isVisible()) return tableActs();
        if (v.open == null) out.addAll(List.of(Act.hint("Arrows: which map"), new Act(F11, "Enter or F11 focus on it", then(v::toggle))));
        else out.addAll(List.of(Act.hint("Arrows choose"), new Act(null, v.onDisk() ? "Enter opens the folder" : "Enter goes in", then(v::enter)), new Act(null, "Backspace back", then(v::back)),
            new Act(F11, "F11 all maps", then(v::toggle))));
        out.add(new Act(null, w.maps.isFocused() ? "Tab to the list" : "Tab to the maps", this::swap));
        if (!v.onDisk()) out.add(new Act(null, "type to filter", w.list.filter::requestFocus));
        else out.addAll(List.of(new Act(F4, "F4 Explorer", w.disk::reveal), new Act(F10, "F10 copy path", w.disk::copy), new Act(F5, "F5 scan again", w.disk::scan)));
        out.addAll(List.of(new Act(F1, "F1 CPU", then(() -> v.focus(littlejlib.rammon.pc.Figures.CPU))), new Act(F3, "F3 RAM", then(() -> v.focus(littlejlib.rammon.pc.Figures.RAM))),
            new Act(F7, "F7 graphics", then(v::graphics)), new Act(F12, v.onDisk() ? "F12 disk load" : "F12 disk", then(v::disk))));
        out.add(new Act(F2, "F2 table of everything", () -> w.tables(true)));
        if (!v.onDisk()) out.add(new Act(F4, "F4 fields", w.fields::open));
        if (!v.onDisk()) out.addAll(List.of(new Act(F8, "F8 end app", on(t -> w.actions.end(w.menus.whole(t)))), new Act(F6, "F6 trim", on(w.actions::reclaim)),
            new Act(CONTEXT_MENU, "Menu key: more", this::popup)));
        out.add(new Act(null, "Esc hides", this::escape));
        return out;
    }

    List<Act> tableActs() {
        var a = w.apps;
        return List.of(Act.hint("type to filter"), Act.hint(a.comparing ? "Left, Right choose an app" : "Up, Down choose \u00b7 Left, Right sort by another figure \u00b7 Enter opens"),
            new Act(F2, a.comparing ? "F2 table" : "F2 compare", () -> a.mode(!a.comparing)), new Act(F4, "F4 fields", w.fields::open),
            new Act(F8, "F8 end app", on(t -> w.actions.end(w.menus.whole(t)))), new Act(F6, "F6 trim", on(w.actions::reclaim)), new Act(CONTEXT_MENU, "Menu key: more", this::popup),
            new Act(F11, "F11 maps", () -> w.tables(false)), new Act(null, "Esc clears, then maps", this::escape));
    }

    /// Those that are in the menu, and refresh; the legend leaves them out because the menu names them with their keys.
    List<Act> quiet() {
        return w.view.onDisk() ? List.of(new Act(CONTEXT_MENU, "", this::popup)) : List.of(new Act(DELETE, "", on(w.actions::end)), new Act(F9, "", on(w.actions::properties)),
            new Act(F10, "", on(w.actions::copy)), new Act(F5, "", w::readNow));
    }

    Runnable then(Runnable change) {
        return () -> {
            change.run();
            w.refresh();
        };
    }

    Runnable on(Consumer<Target> action) {
        return () -> {
            var t = w.menus.target();
            if (t != null) action.accept(t);
        };
    }

    void pressed(KeyEvent e) {
        if (w.view.pc == null) {
            if (e.getCode() == ESCAPE) w.stage.hide();
            return;
        }
        if (e.isControlDown() || e.isAltDown() || e.isMetaDown()) return;
        if (w.fields.isVisible()) w.fields.pressed(e.getCode());
        else if (w.apps.isVisible() ? !inTables(e.getCode()) : !handled(e.getCode())) return;
        e.consume();
    }

    boolean inTables(KeyCode code) {
        switch (code) {
            case ESCAPE -> escape();
            case F1, F3, F7, F12 -> {
                w.tables(false);
                return handled(code);
            }
            case F9, F10 -> { return act(quiet(), code); }
            case F5 -> w.readNow();
            default -> { return w.apps.pressed(code) || act(List.of(tableActs()), code); }
        }
        return true;
    }

    boolean handled(KeyCode code) {
        var map = w.maps.isFocused();
        switch (code) {
            case TAB -> swap();
            case ESCAPE -> escape();
            case UP, DOWN, LEFT, RIGHT -> {
                if (!map) return false;
                then(() -> w.view.arrow(code == LEFT ? -1 : code == RIGHT ? 1 : 0, code == UP ? -1 : code == DOWN ? 1 : 0)).run();
            }
            case HOME -> {
                if (!map) return false;
                then(w.view::all).run();
            }
            case ENTER -> {
                if (w.list.filter.isFocused()) return false;
                if (map) then(w.view::enter).run();
                else open();
            }
            case BACK_SPACE -> { if (w.list.filter.isFocused() || !backspace()) return false; }
            case DELETE -> { if (w.list.filter.isFocused() || !act(code)) return false; }
            default -> { return act(code); }
        }
        return true;
    }

    boolean act(KeyCode code) { return act(List.of(acts(), quiet()), code); }

    boolean act(List<Act> list, KeyCode code) { return act(List.of(list), code); }

    boolean act(java.util.Collection<List<Act>> lists, KeyCode code) {
        for (var all : lists) for (var a : all) if (a.code() == code && a.run() != null) {
            a.run().run();
            return true;
        }
        return false;
    }

    /// The other half gets the keyboard.
    void swap() {
        if (w.maps.isFocused()) w.list.table.requestFocus();
        else w.maps.requestFocus();
        w.refresh();
    }

    /// Enter in the list: an app opens into its processes or closes, a folder is gone into.
    void open() {
        var item = w.list.table.getSelectionModel().getSelectedItem();
        if (item == null) return;
        if (w.view.onDisk()) then(() -> w.disk.enter(item.getValue())).run();
        else item.setExpanded(!item.isExpanded());
    }

    /// Takes back a typed letter, then a process line goes to its app, then one step out.
    boolean backspace() {
        var typed = w.list.typed();
        var item = w.list.table.getSelectionModel().getSelectedItem();
        if (!typed.isEmpty()) w.list.type(typed.substring(0, typed.length() - 1));
        else if (!w.maps.isFocused() && !w.view.onDisk() && item != null && item.getParent() != w.list.table.getRoot()) {
            var app = item.getParent();
            app.setExpanded(false);
            w.list.table.getSelectionModel().clearAndSelect(w.list.table.getRow(app));
        } else then(w.view::back).run();
        return true;
    }

    void escape() {
        if (w.menus.showing()) w.menus.menu.hide();
        else if (w.apps.isVisible()) {
            if (w.apps.typed().isEmpty()) w.tables(false);
            else w.apps.type("");
        } else if (!w.list.typed().isEmpty()) {
            w.list.type("");
            w.maps.requestFocus();
        } else w.stage.hide();
    }

    void popup() {
        var from = w.maps.isFocused() ? w.maps : w.list.table;
        var at = from.localToScreen(40, 60);
        w.menus.popup(at.getX(), at.getY());
    }
}
