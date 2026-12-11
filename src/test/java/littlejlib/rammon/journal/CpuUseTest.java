package littlejlib.rammon.journal;

import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CpuUseTest {

    static ProcessInfo proc(long pid, String name) { return new ProcessInfo(pid, 0, name, 0, 0, 0, 0, Instant.EPOCH); }

    static CpuReading at(long kernelAll, long userAll, long idle, Map<Long, Long> user, Map<Long, Long> kernel) {
        return new CpuReading(0, 4, List.of(proc(0, ""), proc(10, "a.exe"), proc(11, "a.exe"), proc(12, "b.exe")), user, kernel, idle,
            kernelAll, userAll, 0, 0, 2000, 4000, 4000);
    }

    @Test void appsAreSummedAndRankedAsPercentOfTheMachine() {
        var before = at(0, 0, 0, Map.of(10L, 0L, 11L, 0L, 12L, 0L), Map.of(10L, 0L, 11L, 0L, 12L, 0L));
        // 1000 units of machine time over 4 cores, 400 of them idle
        var after = at(700, 300, 400, Map.of(10L, 100L, 11L, 100L, 12L, 50L), Map.of(10L, 50L, 11L, 50L, 12L, 0L));
        var use = CpuUse.between(before, after);
        assertEquals(60, use.total(), 1e-9);
        assertEquals("a", use.apps().getFirst().name());
        assertEquals(30, use.apps().getFirst().cpu(), 1e-9);
        assertEquals(10, use.apps().getFirst().privileged(), 1e-9);
        assertEquals(5, use.apps().get(1).cpu(), 1e-9);
    }

    @Test void aReusedPidNeverGoesNegative() {
        var before = at(0, 0, 0, Map.of(12L, 500L), Map.of());
        var after = at(100, 100, 0, Map.of(12L, 10L), Map.of());
        assertEquals(0, CpuUse.between(before, after).apps().stream().filter(a -> a.name().equals("b")).findFirst().orElseThrow().cpu());
    }
}
