package littlejlib.rammon.fx;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import littlejlib.rammon.journal.Headroom;
import littlejlib.rammon.pc.*;

import java.util.*;
import java.util.stream.Collectors;

/// The top line: may heavy work start, why not, who uses most; and the switch between all maps and one.
final class AdviceBar extends HBox {

    final HBox says = new HBox(5);
    final Label all = new Label("All"), focus = new Label("Focus"), key = new Label("F11"), table = new Label("F2 Table");

    AdviceBar(Runnable toggle) {
        setAlignment(Pos.CENTER_LEFT);
        says.setAlignment(Pos.CENTER_LEFT);
        says.setMinWidth(0);
        HBox.setHgrow(says, Priority.ALWAYS);
        all.getStyleClass().addAll("switch", "left");
        focus.getStyleClass().addAll("switch", "right");
        key.getStyleClass().add("key");
        HBox.setMargin(key, new javafx.geometry.Insets(0, 7, 0, 10));
        table.getStyleClass().addAll("switch", "left", "right");
        HBox.setMargin(table, new javafx.geometry.Insets(0, 0, 0, 10));
        for (var l : List.of(all, focus, key, table)) l.setMinWidth(Region.USE_PREF_SIZE);
        all.setOnMouseClicked(e -> { if (!on(all)) toggle.run(); });
        focus.setOnMouseClicked(e -> { if (!on(focus)) toggle.run(); });
        all.setTooltip(new Tooltip("Every map at once (F11)"));
        focus.setTooltip(new Tooltip("One map large (F11 or Enter)"));
        getChildren().addAll(says, key, all, focus, table);
    }

    static boolean on(Label l) { return l.getStyleClass().contains("on"); }

    void mode(boolean one, boolean tables) {
        table.getStyleClass().remove("on");
        if (tables) table.getStyleClass().add("on");
        (one ? all : focus).getStyleClass().remove("on");
        if (!on(one ? focus : all)) (one ? focus : all).getStyleClass().add("on");
    }

    void show(Pc pc) {
        var room = pc.room();
        var out = new ArrayList<Node>(List.of(text("Heavy work: processor", "say"), verdict(room.cpuWork()), text("\u00b7", "soft"), text("graphics", "say"), verdict(room.gpuWork())));
        var why = room.reasons().stream().map(AdviceBar::brief).collect(Collectors.joining(", "));
        out.add(text("  Why:", "soft"));
        var reasons = text(why.isEmpty() ? "nothing is too high" : why, "say");
        reasons.setMinWidth(0);
        reasons.setTooltip(new Tooltip(why.isEmpty() ? "Nothing is too high" : String.join("\n", room.reasons())));
        out.add(reasons);
        if (room.cpuWork() == Headroom.Verdict.NO || room.gpuWork() == Headroom.Verdict.NO) {
            out.add(text("  Most:", "soft"));
            for (var column : List.of(Figures.RAM, Figures.CPU)) {
                var app = most(pc, column);
                out.add(text(app, "strong"));
                out.add(text(pc.column(column).unit().amount(pc.column(column).unit().count(pc.sum(pc.apps().get(app))[pc.at(column)])) + (column.equals(Figures.CPU) ? " CPU" : ","), "say"));
            }
        }
        for (var n : out) if (n != reasons) ((Label) n).setMinWidth(Region.USE_PREF_SIZE);
        says.getChildren().setAll(out);
    }

    static String most(Pc pc, String column) { return pc.apps().keySet().stream().max(Comparator.comparingDouble(a -> pc.sum(pc.apps().get(a))[pc.at(column)])).orElseThrow(); }

    static Label verdict(Headroom.Verdict v) {
        return switch (v) {
            case GO -> text("go", "go");
            case CAREFUL -> text("careful", "careful");
            case NO -> text("no, not now", "alarm");
        };
    }

    static Label text(String s, String style) {
        var l = new Label(s);
        l.getStyleClass().add(style);
        return l;
    }

    /// The reason in a few words; the whole sentence is in the tooltip.
    static String brief(String reason) {
        return reason.replaceFirst("^(the|a) ", "").replace(" is at ", " ").replace(" is ", " ").replace(" although it has work", "").replaceAll("(\\d) C\\b", "$1 \u00b0C");
    }
}
