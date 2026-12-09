package littlejlib.rammon.fx;

import javafx.scene.SnapshotParameters;
import javafx.scene.canvas.Canvas;
import javafx.scene.image.Image;
import javafx.scene.paint.Color;
import littlejlib.fxtray.FxImages;
import littlejlib.rammon.picture.Kind;

/// A small tree map in the picture's own colours.
final class WindowIcon {

    static Image draw() {
        var canvas = new Canvas(64, 64);
        var g = canvas.getGraphicsContext2D();
        g.setFill(Color.web(Kind.APPS.color));
        g.fillRect(2, 2, 36, 60);
        g.setFill(Color.web(Kind.WINDOWS.color));
        g.fillRect(41, 2, 21, 32);
        g.setFill(Color.web(Kind.FREE.color));
        g.fillRect(41, 37, 21, 25);
        var clear = new SnapshotParameters();
        clear.setFill(Color.TRANSPARENT);
        return FxImages.windowIcon(canvas.snapshot(clear, null));
    }
}
