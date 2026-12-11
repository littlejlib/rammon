package littlejlib.rammon.guard;

import littlejlib.rammon.*;
import littlejlib.rammon.journal.ProcessInfo;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.*;
import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class PressureGuardTest {

    @TempDir Path dir;

    final List<Long> trimmed = new ArrayList<>();
    final Trimmer trimmer = new Trimmer() {
        public boolean trim(long pid) { trimmed.add(pid); return true; }
        public long foregroundPid() { return 0; }
    };

    ProcessInfo proc(long pid, String name, long mb) {
        return new ProcessInfo(pid, 0, name, mb << 20, mb << 20, mb << 20, 1, Instant.EPOCH);
    }

    PressureGuard guard(int percent, boolean sound) {
        return new PressureGuard(() -> new MemoryStats(100, 100 - percent, 0, 0, 0, 0),
            () -> List.of(proc(10, "claude.exe", 200), proc(20, "big.exe", 900)), trimmer, () -> sound, dir);
    }

    @Test void belowSoftOnlyWritesStatus() throws Exception {
        var s = guard(50, false).tick(5000);
        assertEquals("none", s.lastAction());
        assertTrue(trimmed.isEmpty());
        assertEquals(1, s.claudes().size());
        assertTrue(Files.exists(dir.resolve("guard-status.json")));
    }

    @Test void softTrimsClaudeAndHardTrimsOthers() throws Exception {
        assertEquals("trimmed claude", guard(73, false).tick(5000).lastAction());
        assertEquals(List.of(10L), trimmed);
        trimmed.clear();
        assertEquals("trimmed claude, big", guard(80, false).tick(5000).lastAction());
        assertEquals(List.of(10L, 20L), trimmed);
    }

    @Test void soundAndOffSwitchStopTrimming() throws Exception {
        assertTrue(guard(80, true).tick(5000).lastAction().startsWith("sound"));
        Files.createFile(dir.resolve("guard.off"));
        assertEquals("off", guard(80, false).tick(5000).lastAction());
        assertTrue(trimmed.isEmpty());
    }
}
