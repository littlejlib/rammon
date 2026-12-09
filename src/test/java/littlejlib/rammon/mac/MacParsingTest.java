package littlejlib.rammon.mac;

import littlejlib.rammon.journal.ProcessInfo;
import littlejlib.rammon.picture.MacBreakdown;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MacParsingTest {

    static final String VM_STAT = String.join("\n",
        "Mach Virtual Memory Statistics: (page size of 16384 bytes)",
        "Pages free:                               65536.",
        "Pages active:                            100000.",
        "Pages wired down:                         65536.",
        "Pages purgeable:                           6400.",
        "\"Translation faults\":                      999.",
        "File-backed pages:                        65536.",
        "Anonymous pages:                         137472.",
        "Pages occupied by compressor:             32768.");

    @Test void vmStatCountsUsedAsActivityMonitorDoes() {
        var m = Vm.parse(VM_STAT, 8L << 30, "total = 2048.00M  used = 512.00M  free = 1536.00M  (encrypted)", 2);
        assertEquals(1L << 30, m.free());
        assertEquals(2L << 30, m.appMemory());
        assertEquals((2L << 30) + (1L << 30) + (512L << 20), m.used());
        assertEquals(512L << 20, m.swapUsed());
        assertEquals("high", m.pressure());
        assertEquals(m.total() + (2L << 30), m.stats().commitLimit());
    }

    @Test void psLinesKeepPathsWithSpacesAndNameTheOuterApp() {
        var rows = MacProcesses.parse("  501     1  20480 Wed Dec  9 01:02:03 2026     "
            + "/Applications/Some Browser.app/Contents/Frameworks/X.framework/Helpers/Some Browser Helper (Renderer).app/Contents/MacOS/Some Browser Helper (Renderer)\n"
            + "    1     0   1024 Tue Dec  8 10:00:00 2026     /sbin/launchd\n", ZoneOffset.UTC);
        assertEquals(2, rows.size());
        assertEquals(20480 * 1024, rows.getFirst().rss());
        assertEquals(Instant.parse("2026-12-09T01:02:03Z"), rows.getFirst().started());
        assertEquals("Some Browser", MacProcesses.name(rows.getFirst().path()));
        assertEquals("/Applications/Some Browser.app", MacProcesses.bundle(rows.getFirst().path()));
        assertEquals("launchd", MacProcesses.name(rows.getLast().path()));
        assertNull(MacProcesses.bundle(rows.getLast().path()));
    }

    @Test void appsNeverPushTheMapPastInstalledRam() {
        var big = new ProcessInfo(5, 1, "big", 900, 900, 900, 0, Instant.EPOCH);
        var tree = MacBreakdown.of(1000, 400, 100, 100, 150, 50, 200, List.of(big), p -> "main", Map.of());
        assertEquals(1000, tree.bytes());
    }

    @Test void theMapAddsUpToInstalledRam() {
        var tree = MacBreakdown.of(1000, 400, 100, 100, 150, 50, 200, List.of(), p -> "", Map.of());
        assertEquals(1000, tree.bytes());
    }
}
