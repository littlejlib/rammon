package littlejlib.rammon.journal;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DiskUseTest {

    static ProcessInfo proc(long pid, String name) { return new ProcessInfo(pid, 0, name, 0, 0, 0, 0, Instant.EPOCH); }

    @Test void appsAreSummedPerSecondAndIdleOnesLeftOut() {
        var ps = List.of(proc(10, "a.exe"), proc(11, "a.exe"), proc(12, "b.exe"));
        var before = Map.of(10L, new long[] {0, 0}, 11L, new long[] {100, 0}, 12L, new long[] {5, 5});
        var after = Map.of(10L, new long[] {2000, 0}, 11L, new long[] {1100, 400}, 12L, new long[] {5, 5});
        var apps = DiskUse.apps(ps, before, after, 2);
        assertEquals(1, apps.size());
        assertEquals("a", apps.getFirst().name());
        assertEquals(1500, apps.getFirst().readBps(), 1e-9);
        assertEquals(200, apps.getFirst().writeBps(), 1e-9);
    }
}
