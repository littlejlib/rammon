package littlejlib.rammon.win;

import littlejlib.rammon.Display;

import java.io.*;
import java.nio.file.*;
import java.util.List;

/// The icons at the usual sizes, on both taskbar colours, to look at.
public final class Samples {

    public static void write(Path dir) throws IOException {
        Files.createDirectories(dir);
        for (var size : new int[]{16, 20, 24, 32}) ppm(dir.resolve(size + "-rammon.ppm"), IconPainter.sign(size), size, 0x202020);
        for (var size : new int[]{16, 20, 24, 32})
            for (var light : new boolean[]{false, true})
                for (var number : List.of("7", "48", "88", "full")) {
                    var pixels = IconPainter.pixels(new Display(number.equals("full") ? "99" : number, number.equals("full"), List.of()), new Style(size, light));
                    ppm(dir.resolve(size + (light ? "-light-" : "-dark-") + number + ".ppm"), pixels, size, light ? 0xEEEEEE : 0x202020);
                }
    }

    static void ppm(Path file, int[] argb, int n, int back) throws IOException {
        var out = new ByteArrayOutputStream();
        out.write(("P6\n" + n + " " + n + "\n255\n").getBytes());
        for (var p : argb) {
            var c = IconPainter.blend(back, p & 0xFFFFFF, p >>> 24);
            out.write(c >> 16);
            out.write(c >> 8);
            out.write(c);
        }
        Files.write(file, out.toByteArray());
    }
}
