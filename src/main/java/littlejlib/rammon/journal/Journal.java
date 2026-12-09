package littlejlib.rammon.journal;

import littlejlib.rammon.MemoryProbe;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;

/** tick() every 30 minutes records, checks and returns only newly raised alerts. */
public final class Journal {

    static final int APPS_KEPT = 25;
    static final Duration WEEK = Duration.ofDays(7), DAY = Duration.ofHours(24);

    final MemoryProbe memory;
    final ProcessProbe processes;
    final PoolProbe pool;
    final Path dir;
    final JournalFiles files;

    public Journal(MemoryProbe memory, ProcessProbe processes, PoolProbe pool, Path dir) {
        this.memory = memory;
        this.processes = processes;
        this.pool = pool;
        this.dir = dir;
        files = new JournalFiles(dir);
    }

    public static Path defaultDir() { return Path.of(System.getProperty("user.home"), "littlejlib", "rammon"); }

    public List<Alert> tick(Instant now) {
        var m = memory.read();
        var tags = pool.tags();
        var tokens = tags.stream().filter(t -> t.tag().equals("Toke")).mapToLong(PoolTag::live).findFirst().orElse(-1);
        files.append(new Sample(now, m.total(), m.available(), m.committed(), m.commitLimit(), m.pagedPool(), m.nonPagedPool(),
            tokens, AppUse.top(processes.snapshot(), APPS_KEPT)));
        var active = Rules.check(files.last(WEEK, now));
        var fresh = new AlertState(dir).fresh(active, now);
        if (!fresh.isEmpty()) evidence(now, active, tags);
        return fresh;
    }

    /** The report over what is already recorded; it takes no new sample. */
    public String report(Instant now) {
        return Report.write(files.last(DAY, now), Rules.check(files.last(WEEK, now)));
    }

    void evidence(Instant now, List<Alert> active, List<PoolTag> tags) {
        var top = tags.stream().sorted(Comparator.comparingLong(PoolTag::bytes).reversed()).limit(15)
            .map(t -> "- " + t.tag() + ": " + Size.of(t.bytes()) + " (paged " + Size.of(t.pagedBytes()) + "), " + t.live() + " live").toList();
        try {
            var folder = Files.createDirectories(dir.resolve("alerts"));
            Files.writeString(folder.resolve(now.toString().substring(0, 19).replace(":", "") + "Z.md"),
                Report.write(files.last(DAY, now), active) + (top.isEmpty() ? "" : "\n## For a technical helper: what holds Windows' own memory\n\n"
                    + "Each line is a kernel pool tag, a 4-letter label for the part that asked for the memory (Toke = security tokens).\n\n" + String.join("\n", top) + "\n"));
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
