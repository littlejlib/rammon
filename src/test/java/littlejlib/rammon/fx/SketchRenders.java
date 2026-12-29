package littlejlib.rammon.fx;

import javafx.animation.PauseTransition;
import javafx.application.*;
import javafx.scene.Scene;
import javafx.scene.image.PixelFormat;
import javafx.stage.Stage;
import javafx.util.Duration;
import littlejlib.fxtray.Png;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/// Draws the one window with the sketch's data, one picture for each screen of the sketch, off screen. Run `SketchTrial <folder>`.
public final class SketchRenders extends Application {

    final Deque<Runnable> steps = new ArrayDeque<>();
    Path out;

    @Override public void start(Stage primary) throws IOException {
        out = Path.of(getParameters().getUnnamed().getFirst());
        Platform.setImplicitExit(false);
        step("2-all", "normal", w -> {});
        step("2b-trouble", "trouble", w -> {});
        step("3-ram", "normal", w -> { w.list.open.add("java-build"); w.view.focus("ram"); });
        step("3b-quiet", "quiet", w -> w.view.focus("nvidia.memory"));
        step("3c-menu", "normal", w -> { w.view.focus("ram"); w.refresh(); w.menus.popup(150, 220); });
        step("4-disk", "normal", w -> { w.view.focus("disk.space"); w.view.block = "Users"; });
        step("5-cpu", "normal", w -> w.view.focus("cpu"));
        step("6-in-app", "normal", w -> { w.view.focus("ram"); w.view.enter(); });
        step("7-list", "normal", w -> { w.view.focus("nvidia.load"); w.list.table.requestFocus(); });
        step("8-table", "normal", w -> { w.tables(true); w.apps.type("browser|editr|mail|chat"); w.apps.open.add("chat"); });
        step("8b-table-all", "normal", w -> w.tables(true));
        step("9-compare", "normal", w -> { w.tables(true); w.apps.type("browser|java|model"); w.apps.mode(true); });
        step("9b-compare-none", "normal", w -> { w.tables(true); w.apps.mode(true); });
        step("10-wrong", "normal", w -> { w.tables(true); w.apps.type("browser"); w.apps.type("browser|("); });
        step("11-fields", "normal", w -> { w.tables(true); w.apps.type("browser|java|model"); w.apps.mode(true); w.fields.open(); });
        steps.add(Platform::exit);
        next();
    }

    void step(String name, String set, java.util.function.Consumer<PcWindow> go) throws IOException {
        var source = new SketchPc(set, out.resolve("scan"));
        steps.add(() -> {
            var w = new PcWindow(new WinHost(), () -> source);
            w.source = source;
            w.stage.show();
            w.maps.requestFocus();
            w.arrived(source.read());
            go.accept(w);
            w.refresh();
            later(() -> {
                picture(w.stage.getScene(), name);
                if (w.menus.menu != null) {
                    picture(w.menus.menu.getScene(), name + "-popup");
                    w.menus.menu.hide();
                }
                w.stage.hide();
                next();
            });
        });
    }

    void next() { steps.remove().run(); }

    static void later(Runnable r) {
        var wait = new PauseTransition(Duration.millis(700));
        wait.setOnFinished(e -> r.run());
        wait.play();
    }

    void picture(Scene scene, String name) {
        var shot = scene.snapshot(null);
        var w = (int) shot.getWidth();
        var h = (int) shot.getHeight();
        var px = new int[w * h];
        shot.getPixelReader().getPixels(0, 0, w, h, PixelFormat.getIntArgbInstance(), px, 0, w);
        try { Files.write(out.resolve(name + ".png"), Png.encode(px, w, h)); } catch (IOException e) { e.printStackTrace(); }
    }
}
