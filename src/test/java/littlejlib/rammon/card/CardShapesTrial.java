package littlejlib.rammon.card;

import javafx.application.*;
import javafx.scene.canvas.Canvas;
import javafx.scene.SnapshotParameters;
import javafx.scene.paint.Color;
import javafx.scene.transform.Transform;
import javafx.stage.Stage;
import littlejlib.rammon.MemoryStats;
import littlejlib.rammon.journal.*;

import java.io.ByteArrayOutputStream;
import java.nio.file.*;
import java.util.*;

/// Paints the card for a vertical and a low horizontal taskbar, calm and too hot, as PPM pictures in the given folder. Nothing appears on the screen.
public final class CardShapesTrial extends Application {

    static final long GB = 1L << 30;

    @Override public void start(Stage unused) throws Exception {
        var dir = Path.of(getParameters().getRaw().getFirst());
        for (var hot : new boolean[] {false, true}) for (var vertical : new boolean[] {true, false}) {
            var card = new TaskbarCard(dir, () -> ram(hot), List::of, which -> {}, () -> {});
            card.ram = ram(hot);
            card.vitals = vitals(hot);
            card.vertical = vertical;
            card.height = CardModel.of(card.ram, card.vitals).height();
            card.canvas.setWidth(vertical ? 122 : CardPainter.WIDTH + 2 * TaskbarCard.GAP);
            card.canvas.setHeight(vertical ? card.height + 2 * TaskbarCard.GAP : 48);
            card.paint();
            write(card.canvas, dir.resolve("shape-" + (vertical ? "vertical" : "horizontal") + (hot ? "-hot" : "") + ".ppm"));
        }
        Platform.exit();
    }

    static MemoryStats ram(boolean hot) { return new MemoryStats(16 * GB, (hot ? 1 : 6) * GB, GB, GB, GB, GB); }

    static Vitals vitals(boolean hot) {
        var amd = new GpuAdapter("a", "Built-in", GpuAdapter.AMD, 0, new GpuSensors(hot ? 91 : 59, -1, -1, -1, -1, 0, GB / 2, GB / 4));
        var nv = new GpuAdapter("n", "Card", GpuAdapter.NVIDIA, 0, new GpuSensors(hot ? 84 : 54, 9000, 200, 2100, 102, 1, 6 * GB, (hot ? 1 : 57) * GB / 10));
        return new Vitals(new Sensors(hot ? 1000 : 220, 100, nv.tempC(), 2000, 3200, List.of(), List.of(),
            new Thermal(hot ? 93 : 61, 55, 100, hot ? 81 : 48, 9000, hot ? 1980 : 3900, hot, false)), new GpuUse(List.of(amd, nv), Map.of("a", 63.0, "n", hot ? 100.0 : 8.0), List.of()));
    }

    static void write(Canvas canvas, Path file) throws Exception {
        var p = new SnapshotParameters();
        p.setFill(Color.web("#707070"));
        p.setTransform(Transform.scale(4, 4));
        var image = canvas.snapshot(p, null);
        var out = new ByteArrayOutputStream();
        out.write(("P6\n" + (int) image.getWidth() + " " + (int) image.getHeight() + "\n255\n").getBytes());
        for (var y = 0; y < (int) image.getHeight(); y++) for (var x = 0; x < (int) image.getWidth(); x++) {
            var c = image.getPixelReader().getArgb(x, y);
            out.write(c >> 16);
            out.write(c >> 8);
            out.write(c);
        }
        Files.write(file, out.toByteArray());
    }
}
