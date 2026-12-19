package littlejlib.rammon.win;

import littlejlib.rammon.Display;

/// The tray icon as straight ARGB pixels, for whoever shows it.
public final class TrayIconPixels {

    public static int[] of(Display d, int size, boolean lightTaskbar, boolean alert) {
        var pixels = IconPainter.pixels(d, new Style(size, lightTaskbar));
        return alert ? IconPainter.dot(pixels, size) : pixels;
    }

    /// rammon's own icon, for while the taskbar card shows the numbers.
    public static int[] rammon(int size, boolean alert) {
        var pixels = IconPainter.sign(size);
        return alert ? IconPainter.dot(pixels, size) : pixels;
    }
}
