package littlejlib.rammon.journal;

import littlejlib.rammon.journal.win.WinProcessProbe;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

@EnabledOnOs(OS.WINDOWS)
class WinProcessProbeTest {

    @Test void findsThisProcessWithPlausibleFigures() {
        var self = ProcessHandle.current();
        var found = new WinProcessProbe().snapshot().stream().filter(p -> p.pid() == self.pid()).findFirst().orElseThrow();
        assertTrue(found.name().toLowerCase().startsWith("java"), found.name());
        assertEquals(self.parent().orElseThrow().pid(), found.parentPid());
        assertTrue(found.privateBytes() > 1 << 20 && found.workingSet() >= found.privateWorkingSet() && found.handles() > 0);
        var drift = Duration.between(self.info().startInstant().orElseThrow(), found.started()).abs();
        assertTrue(drift.toSeconds() < 2, drift.toString());
    }
}
