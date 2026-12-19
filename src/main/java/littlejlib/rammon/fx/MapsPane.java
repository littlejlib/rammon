package littlejlib.rammon.fx;

import javafx.geometry.Pos;
import javafx.scene.canvas.Canvas;
import javafx.scene.control.*;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.*;

import java.util.*;

/// The left half of the window: all maps or the focus on one. It holds the keyboard as one thing, so switching never loses it.
final class MapsPane extends Region {

    final View view;
    final Runnable changed;
    final Canvas canvas = new Canvas();
    final HBox steps = new HBox(6);
    List<Hit> hits = List.of();
    List<String> stepped;
    /// What the disk's map says below itself: when it was scanned, or how far a scan is.
    String busy = "";

    MapsPane(View view, Runnable changed) {
        this.view = view;
        this.changed = changed;
        steps.setAlignment(Pos.CENTER_LEFT);
        steps.setManaged(false);
        getChildren().addAll(canvas, steps);
        setMinSize(0, 0);
        setFocusTraversable(true);
        focusedProperty().addListener((o, a, b) -> draw());
        setOnMousePressed(this::press);
    }

    @Override protected void layoutChildren() {
        canvas.setWidth(getWidth());
        canvas.setHeight(getHeight());
        steps.resizeRelocate(0, FocusMap.STEPS, getWidth(), 28);
        draw();
    }

    void draw() {
        var g = canvas.getGraphicsContext2D();
        g.setFill(Ink.BACK);
        g.fillRect(0, 0, getWidth(), getHeight());
        steps.setVisible(view.open != null);
        var found = new ArrayList<Hit>();
        if (view.pc == null) new Pen(g).say(4, 20, "Reading ...", 15, true, Ink.DIM);
        else if (view.open == null) AllMaps.draw(new Pen(g), view, getWidth(), getHeight(), isFocused(), found);
        else {
            steps();
            FocusMap.draw(new Pen(g), view, busy, getWidth(), getHeight(), isFocused(), found);
        }
        hits = found;
    }

    /// The way in, one button for each step; the first leads back to all maps.
    void steps() {
        var way = new ArrayList<>(List.of("All", view.pc.meter(view.open).name()));
        way.addAll(view.path);
        if (way.equals(stepped)) return;
        stepped = way;
        steps.getChildren().setAll(button("\u2190 Back", "One step out (Backspace)", () -> view.back()));
        for (var i = 0; i < way.size(); i++) {
            if (i > 0) steps.getChildren().add(new Label("\u203a"));
            var depth = i - 1;
            var b = button(way.get(i), i == 0 ? "All maps (F11)" : "Back to here", () -> view.to(depth));
            b.setDisable(i == way.size() - 1);
            steps.getChildren().add(b);
        }
    }

    Button button(String text, String tip, Runnable go) {
        var b = new Button(text);
        b.setMnemonicParsing(false);
        b.setFocusTraversable(false);
        b.getStyleClass().add("step");
        b.setTooltip(new Tooltip(tip));
        b.setOnAction(e -> {
            go.run();
            requestFocus();
            changed.run();
        });
        return b;
    }

    void press(MouseEvent e) {
        requestFocus();
        var hit = hits.reversed().stream().filter(h -> h.has(e.getX(), e.getY())).findFirst().orElse(null);
        if (hit == null) return;
        if (view.open == null) {
            view.framed = hit.meter();
            if (hit.block() != null && view.pc.apps().containsKey(hit.block())) view.app = hit.block();
        } else if (hit.block() == null) view.focus(hit.meter());
        else view.choose(hit.block());
        if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2 && (view.open == null || hit.block() != null)) view.enter();
        changed.run();
    }
}
