package littlejlib.rammon.journal;

import littlejlib.rammon.MemoryStats;
import littlejlib.rammon.journal.win.WinPoolProbe;
import littlejlib.rammon.journal.win.WinProcessProbe;
import littlejlib.rammon.win.WinMemoryProbe;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.function.IntFunction;
import java.util.stream.IntStream;

import static littlejlib.rammon.journal.Size.GB;
import static org.junit.jupiter.api.Assertions.*;

class JournalTest {

    static final Instant T = Instant.parse("2030-01-10T12:00:00Z");

    @TempDir Path dir;

    static Sample sample(Instant t, long available, long kernel, long appBytes) {
        return new Sample(t, 16 * GB, available, 8 * GB, 20 * GB, kernel, 0, 4000,
            List.of(new AppUse("a\"b\\c.exe", 1, appBytes, appBytes, 10, T)));
    }

    static List<Sample> series(IntFunction<Sample> f) { return IntStream.range(0, 36).mapToObj(f).toList(); }

    @Test void lineRoundTripsAndBrokenLinesAreSkipped() throws Exception {
        var files = new JournalFiles(dir);
        var s = sample(T, 8 * GB, GB, GB);
        files.append(s);
        Files.writeString(files.file(JournalFiles.day(T)), "{\"time\":\"20", StandardOpenOption.APPEND);
        assertEquals(List.of(s), files.last(Duration.ofHours(1), T));
    }

    @Test void kernelDoublingAlertsOnceThenStaysQuiet() {
        var history = List.of(sample(T.minus(Duration.ofDays(3)), 8 * GB, GB * 7 / 10, GB), sample(T, 8 * GB, 26 * GB / 10, GB));
        var active = Rules.check(history);
        assertEquals(List.of("kernel"), active.stream().map(Alert::key).toList());
        var state = new AlertState(dir);
        assertEquals(1, state.fresh(active, T).size());
        assertEquals(0, state.fresh(active, T.plusSeconds(600)).size());
        assertEquals(1, state.fresh(active, T.plus(Duration.ofDays(4))).size());
    }

    @Test void lowRamAndSteadyGrowthAreFoundAndAQuietSystemIsNot() {
        assertTrue(Rules.check(series(i -> sample(T.plusSeconds(600L * i), 8 * GB, GB, GB))).isEmpty());
        var bad = series(i -> sample(T.plusSeconds(600L * i), GB, GB, GB + i * GB / 10));
        assertEquals(List.of("low", "growing:a\"b\\c.exe"), Rules.check(bad).stream().map(Alert::key).toList());
    }

    @Test @EnabledOnOs(OS.WINDOWS) void ticksOnThisMachine() throws Exception {
        var journal = new Journal(new WinMemoryProbe(), new WinProcessProbe(), new WinPoolProbe(), dir);
        var now = Instant.now();
        journal.tick(now);
        var sample = new JournalFiles(dir).last(Duration.ofMinutes(1), now).getLast();
        assertTrue(sample.tokens() > 100 && !sample.apps().isEmpty(), "tokens " + sample.tokens());
        assertTrue(journal.report(now).contains("## Largest apps now"));
        Files.writeString(Path.of("target", "sample-report.md"), journal.report(now));
    }

    @Test void aNewAlertSavesEvidenceWithPoolTags() throws Exception {
        var journal = new Journal(() -> new MemoryStats(16 * GB, 8 * GB, 8 * GB, 20 * GB, 4 * GB, 0), List::of,
            () -> List.of(new PoolTag("Toke", 2 * GB, 0, 900_000)), dir);
        assertEquals(List.of("kernel", "tokens"), journal.tick(T).stream().map(Alert::key).toList());
        var evidence = Files.readString(dir.resolve("alerts").resolve("2030-01-10T120000Z.md"));
        assertTrue(evidence.contains("- Toke: 2.0 GB") && evidence.contains("900000 tokens are alive"), evidence);
    }
}
