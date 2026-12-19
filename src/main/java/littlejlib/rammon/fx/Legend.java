package littlejlib.rammon.fx;

import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.FlowPane;

import java.util.*;

/// The keys, always in sight at the bottom, and each a button.
final class Legend extends FlowPane {

    List<String> shown = List.of();

    void show(List<Act> acts) {
        var texts = acts.stream().map(Act::text).toList();
        if (texts.equals(shown)) return;
        shown = texts;
        var out = new ArrayList<Node>();
        for (var a : acts) {
            if (!out.isEmpty()) out.add(label(" \u00b7 "));
            var l = label(a.text());
            if (a.run() != null) {
                l.getStyleClass().add("act");
                l.setOnMouseClicked(e -> a.run().run());
            }
            out.add(l);
        }
        getChildren().setAll(out);
    }

    static Label label(String s) {
        var l = new Label(s);
        l.getStyleClass().add("keys");
        return l;
    }
}
