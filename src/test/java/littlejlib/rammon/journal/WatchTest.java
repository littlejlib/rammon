package littlejlib.rammon.journal;

import littlejlib.rammon.cli.Watch;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class WatchTest {

    static final Instant T = Instant.parse("2030-01-10T12:00:00Z");

    @TempDir Path dir;

    @Test void aWatchIsAddedListedHeldForItsMinutesAndEndsByItself() {
        var watches = new Watches(dir);
        assertTrue(Watch.run(new ArrayList<>(List.of("cpu", "code", "--over", "15", "--for", "2", "--hours", "1")), watches, T).startsWith("Watching: cpu code over 15% for 2 min"));
        assertTrue(Watch.run(new ArrayList<>(), watches, T).startsWith("1  cpu code"));
        var heat = new Heat();
        var s = new Sensors(200, 0, -1, 0, 0, List.of(new AppLoad("Code", 160, 0)), List.of());
        assertTrue(heat.observe(s, T, watches.active(T)).isEmpty());
        assertEquals(List.of("watch:cpu:code"), heat.observe(s, T.plusSeconds(120), watches.active(T)).stream().map(Alert::key).toList());
        assertTrue(watches.active(T.plusSeconds(3601)).isEmpty());
    }

    @Test void aFreeSpaceWatchFiresAtOnceAndRemoveWorks() {
        var watches = new Watches(dir);
        Watch.run(new ArrayList<>(List.of("free", "D:", "--under", "400")), watches, T);
        var s = new Sensors(0, 0, -1, 0, 0, List.of(), List.of(new Volume("D:", 300L << 30, 900L << 30)));
        assertEquals(List.of("watch:free:D:"), new Heat().observe(s, T, watches.active(T)).stream().map(Alert::key).toList());
        assertEquals("Removed.", Watch.run(new ArrayList<>(List.of("remove", "1")), watches, T));
        assertTrue(watches.active(T).isEmpty());
    }

    @Test void theTrayShowsWhatIsHotRightNow() {
        var s = new Sensors(640, 300, 72, 2000, 4000, List.of(new AppLoad("wsm", 310, 0), new AppLoad("tabs", 10, 190)), List.of(new Volume("C:", 5L << 30, 400L << 30)));
        var lines = Rules.hot(s);
        assertEquals("CPU 64%, clock 2.0 of 4.0 GHz   GPU 30% 72 C", lines.getFirst());
        assertEquals(List.of("  hot: wsm CPU 31%", "  hot: tabs CPU 1%, GPU 19%", "C: 5.0 GB free"), lines.subList(1, 4));
    }
}
