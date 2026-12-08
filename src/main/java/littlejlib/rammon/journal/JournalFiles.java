package littlejlib.rammon.journal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;

import static java.nio.file.StandardOpenOption.APPEND;
import static java.nio.file.StandardOpenOption.CREATE;

/** One JSON-lines file per UTC day under dir/journal. */
final class JournalFiles {

    static final int KEEP_DAYS = 30;

    final Path dir;

    JournalFiles(Path dir) { this.dir = dir.resolve("journal"); }

    Path file(LocalDate day) { return dir.resolve(day + ".jsonl"); }

    static LocalDate day(Instant t) { return LocalDate.ofInstant(t, ZoneOffset.UTC); }

    void append(Sample s) {
        try {
            Files.createDirectories(dir);
            Files.writeString(file(day(s.time())), SampleLine.write(s) + "\n", CREATE, APPEND);
            prune(day(s.time()).minusDays(KEEP_DAYS));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }

    void prune(LocalDate before) throws IOException {
        try (var files = Files.newDirectoryStream(dir, "????-??-??.jsonl")) {
            for (var f : files)
                if (f.getFileName().toString().substring(0, 10).compareTo(before.toString()) < 0) Files.delete(f);
        }
    }

    /** Oldest first. A line cut short by a crash or power loss is skipped. */
    List<Sample> since(Instant from, Instant to) {
        var out = new ArrayList<Sample>();
        for (var day = day(from); !day.isAfter(day(to)); day = day.plusDays(1)) {
            if (!Files.exists(file(day))) continue;
            try {
                for (var line : Files.readAllLines(file(day))) {
                    try {
                        var s = SampleLine.read(line);
                        if (!s.time().isBefore(from) && !s.time().isAfter(to)) out.add(s);
                    } catch (RuntimeException broken) { }
                }
            } catch (IOException e) { throw new UncheckedIOException(e); }
        }
        return out;
    }

    List<Sample> last(Duration span, Instant now) { return since(now.minus(span), now); }
}
