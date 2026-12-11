package littlejlib.rammon.cleanup;

import littlejlib.rammon.journal.Journal;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;

import static java.nio.file.StandardOpenOption.*;

/// One short line per command run, in actions.log beside the journal; the file is kept small.
public final class ActionLog {

    static final long MAX = 256 * 1024;

    public static void add(String line) {
        try {
            var dir = Journal.defaultDir();
            Files.createDirectories(dir);
            var f = dir.resolve("actions.log");
            if (Files.exists(f) && Files.size(f) > MAX) {
                var all = Files.readAllLines(f);
                Files.write(f, all.subList(all.size() / 2, all.size()));
            }
            Files.writeString(f, Instant.now() + " " + line + "\n", CREATE, APPEND);
        } catch (IOException ignored) { }
    }
}
