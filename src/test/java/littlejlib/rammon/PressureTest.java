package littlejlib.rammon;

import littlejlib.rammon.journal.ProcessInfo;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.junit.jupiter.api.Assertions.*;

class PressureTest {

    static MemoryStats available(long percent) { return new MemoryStats(10000, percent * 100, 1000, 2000, 0, 0); }

    @Test void reportsOncePerEpisodeAfterItLasts() {
        var p = new Pressure();
        var t = Instant.EPOCH;
        assertFalse(p.report(available(3), t));
        assertFalse(p.report(available(3), t.plusSeconds(10)));
        assertTrue(p.report(available(3), t.plusSeconds(20)));
        assertFalse(p.report(available(3), t.plusSeconds(60)));
        assertFalse(p.report(available(6), t.plusSeconds(61)));
        assertFalse(p.report(available(3), t.plusSeconds(90)));
        assertFalse(p.report(available(3), t.plusSeconds(120)));
        assertFalse(p.report(available(50), t.plusSeconds(121)));
        assertFalse(p.report(available(3), t.plusSeconds(130)));
        assertTrue(p.report(available(3), t.plusSeconds(150)));
    }

    @Test void windowsProcessesAreProtected() {
        var lsass = new ProcessInfo(700, 4, "lsass.exe", 0, 0, 0, 0, Instant.EPOCH);
        var app = new ProcessInfo(900, 4, "editor.exe", 0, 0, 0, 0, Instant.EPOCH);
        assertNotNull(Protection.reason(lsass, false, 1));
        assertNotNull(Protection.reason(app, true, 1));
        assertNotNull(Protection.reason(app, false, 900));
        assertNull(Protection.reason(app, false, 1));
    }
}
