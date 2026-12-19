package littlejlib.rammon.fx;

import javafx.application.Application;

/// The one window beside its sketch: `SketchTrial <folder>` writes a picture for each screen. With -Dglass.platform=Headless nothing appears on screen.
public final class SketchTrial {

    public static void main(String[] args) { Application.launch(SketchRenders.class, args); }
}
