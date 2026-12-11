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
        return new Sample(t, 16 * GB, available, 8 * GB, 20 * GB, kernel, 0, 4000, Instant.EPOCH, -1,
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

    @Test @EnabledOnOs(OS.WINDOWS) void ticksWithSensorsOnThisMachine() throws Exception {
        var journal = new Journal(new WinMemoryProbe(), new WinProcessProbe(), new WinPoolProbe(), dir).withSensors(new littlejlib.rammon.journal.win.WinSensorProbe());
        var now = Instant.now();
        journal.tick(now);
        var sensors = new JournalFiles(dir).last(Duration.ofMinutes(1), now).getLast().sensors();
        assertTrue(sensors.known() && !sensors.volumes().isEmpty(), sensors.toString());
        assertTrue(journal.report(now).contains("## CPU, GPU and disk"));
        journal.heat(now);
    }

    static Sample booted(Instant t, Instant boot, long kernel, long tokens) {
        return new Sample(t, 16 * GB, 8 * GB, 8 * GB, 20 * GB, kernel, 0, tokens, boot, 300 * Size.MB, List.of());
    }

    @Test void slowGrowthSinceBootAndATokenLevelAlertWithoutAnyJump() {
        var boot = T.minus(Duration.ofDays(2));
        var history = List.of(booted(boot.plusSeconds(600), boot, 4 * GB / 5, 4500), booted(T.minus(Duration.ofDays(1)), boot, 2 * GB, 9000), booted(T, boot, 12 * GB / 5, 50_500));
        assertEquals(List.of("kernel", "tokens"), Rules.check(history).stream().map(Alert::key).toList());
        assertTrue(Rules.check(history).getFirst().detail().contains("grown by 1.6 GB"), Rules.check(history).getFirst().detail());
        assertTrue(Rules.check(history).getLast().detail().contains("2 d 0 h up"), Rules.check(history).getLast().detail());
        var fresh = List.of(booted(boot.plusSeconds(600), boot, GB, 4500), booted(T, boot, 3 * GB / 2, 14_000));
        assertTrue(Rules.check(fresh).isEmpty());
    }

    @Test void aLineWithoutBootStillReadsAndTheNewFieldsRoundTrip() {
        var old = "{\"time\":\"2030-01-10T12:00:00Z\",\"total\":1,\"available\":1,\"committed\":1,\"commitLimit\":1,\"pagedPool\":1,\"nonPagedPool\":1,\"tokens\":5,\"apps\":[]}";
        var s = SampleLine.read(old);
        assertFalse(s.bootKnown());
        assertEquals(-1, s.compressed());
        var now = booted(T, T.minus(Duration.ofHours(30)), GB, 4500);
        assertEquals(now, SampleLine.read(SampleLine.write(now)));
        assertEquals(List.of("Up 1 d 6 h", "Security tokens 4,500", "Compressed memory 300 MB"), Rules.glance(now, T));
    }

    @Test void aNewAlertSavesEvidenceWithPoolTags() throws Exception {
        var journal = new Journal(() -> new MemoryStats(16 * GB, 8 * GB, 8 * GB, 20 * GB, 4 * GB, 0), List::of,
            () -> List.of(new PoolTag("Toke", 2 * GB, 0, 900_000)), dir);
        assertEquals(List.of("kernel", "tokens"), journal.tick(T).stream().map(Alert::key).toList());
        var evidence = Files.readString(dir.resolve("alerts").resolve("2030-01-10T120000Z.md"));
        assertTrue(evidence.contains("- Toke: 2.0 GB") && evidence.contains("900000 tokens are alive"), evidence);
    }
}
