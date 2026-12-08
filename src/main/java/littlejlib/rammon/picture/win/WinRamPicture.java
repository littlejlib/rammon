package littlejlib.rammon.picture.win;

import littlejlib.rammon.journal.win.WinProcessProbe;
import littlejlib.rammon.picture.Breakdown;
import littlejlib.rammon.picture.Node;
import littlejlib.rammon.picture.SvgPicture;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

/** Takes one snapshot and writes its picture into dir. */
public final class WinRamPicture {

    /** For the live page only: it carries session names, which must not be saved anywhere. */
    public static Node snapshot() { return tree(ClaudeSessions.read(), BrowserPages.labels); }

    static Node tree(Map<Long, String> sessions, Map<Long, String> pages) {
        return Breakdown.of(WinPhysicalMemory.read(), new WinProcessProbe().snapshot(), p -> pages.containsKey(p.pid()) ? pages.get(p.pid()) : WinProcessRole.of(p), sessions);
    }

    public static Path write(Path dir) {
        var now = LocalDateTime.now();
        var tree = tree(Map.of(), Map.of());
        try {
            var file = Files.createDirectories(dir).resolve("ram-" + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")) + ".svg");
            return Files.writeString(file, SvgPicture.draw(tree, now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
