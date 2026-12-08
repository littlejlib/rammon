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

/** Takes one snapshot and writes its picture into dir. */
public final class WinRamPicture {

    public static Node snapshot() {
        return Breakdown.of(WinPhysicalMemory.read(), new WinProcessProbe().snapshot(), WinProcessRole::of);
    }

    public static Path write(Path dir) {
        var now = LocalDateTime.now();
        var tree = snapshot();
        try {
            var file = Files.createDirectories(dir).resolve("ram-" + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")) + ".svg");
            return Files.writeString(file, SvgPicture.draw(tree, now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
