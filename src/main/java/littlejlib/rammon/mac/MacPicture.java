package littlejlib.rammon.mac;

import littlejlib.rammon.journal.Journal;
import littlejlib.rammon.picture.*;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Map;

final class MacPicture {

    static Node snapshot() {
        var processes = new MacProcesses();
        var list = processes.snapshot();
        var m = Vm.read();
        return MacBreakdown.of(m.total(), m.appMemory(), m.wired(), m.compressed(), m.fileBacked(), m.purgeable(), m.free(),
            list, processes::role, Map.of());
    }

    static Path write() {
        var now = LocalDateTime.now();
        var tree = snapshot();
        try {
            var file = Files.createDirectories(Journal.defaultDir().resolve("pictures"))
                .resolve("ram-" + now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd-HHmmss")) + ".svg");
            return Files.writeString(file, SvgPicture.draw(tree, now.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    static void show(Path file) {
        if (Sh.run("open", file.toString()).exit() != 0) Sh.run("open", "-a", "Safari", file.toString());
    }
}
