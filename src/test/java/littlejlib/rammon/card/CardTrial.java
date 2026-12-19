package littlejlib.rammon.card;

import javafx.application.*;
import javafx.scene.*;
import javafx.scene.image.*;
import javafx.scene.paint.Color;
import javafx.stage.Stage;
import littlejlib.rammon.journal.win.WinSensorProbe;
import littlejlib.rammon.win.WinMemoryProbe;

import java.io.ByteArrayOutputStream;
import java.nio.file.*;

/// Writes the card's pop-up, made from this PC's live figures, as a PPM picture. Nothing appears on the screen.
public final class CardTrial extends Application {

    @Override public void start(Stage unused) throws Exception {
        var box = CardDetails.of(new WinMemoryProbe().read(), new WinSensorProbe().read(1000));
        new Scene(new Group(box), Color.web("#202020"));
        box.applyCss();
        box.layout();
        var p = new SnapshotParameters();
        p.setFill(Color.web("#202020"));
        var image = box.snapshot(p, null);
        var out = new ByteArrayOutputStream();
        out.write(("P6\n" + (int) image.getWidth() + " " + (int) image.getHeight() + "\n255\n").getBytes());
        for (var y = 0; y < (int) image.getHeight(); y++) for (var x = 0; x < (int) image.getWidth(); x++) {
            var c = image.getPixelReader().getArgb(x, y);
            out.write(c >> 16);
            out.write(c >> 8);
            out.write(c);
        }
        Files.write(Path.of(getParameters().getRaw().getFirst()), out.toByteArray());
        Platform.exit();
    }
}
