package littlejlib.rammon.cleanup;

import littlejlib.rammon.journal.Journal;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

import static java.nio.file.StandardOpenOption.*;

/// Which processes rammon trimmed and when, so that their small RAM figure is not taken for a real one. One `millis pid` line each.
public final class TrimMarks {

    static final long MAX = 64 * 1024;

    public static Path file() { return Journal.defaultDir().resolve("trimmed.tsv"); }

    public static void add(Path file, long pid, Instant at) {
        try {
            Files.createDirectories(file.getParent());
            if (Files.exists(file) && Files.size(file) > MAX) {
                var all = Files.readAllLines(file);
                Files.write(file, all.subList(all.size() / 2, all.size()));
            }
            Files.writeString(file, at.toEpochMilli() + "\t" + pid + "\n", CREATE, APPEND);
        } catch (IOException ignored) { }
    }

    /// The last trim of each process since `from`.
    public static Map<Long, Instant> since(Path file, Instant from) {
        var out = new HashMap<Long, Instant>();
        try {
            if (!Files.exists(file)) return out;
            for (var line : Files.readAllLines(file)) {
                var tab = line.indexOf('\t');
                if (tab < 0) continue;
                try {
                    var at = Instant.ofEpochMilli(Long.parseLong(line.substring(0, tab)));
                    if (!at.isBefore(from)) out.put(Long.parseLong(line.substring(tab + 1).strip()), at);
                } catch (NumberFormatException ignored) { }
            }
        } catch (IOException ignored) { }
        return out;
    }
}
