package littlejlib.rammon.fx;

import littlejlib.rammon.journal.ProcessInfo;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ProcessFilterTest {

    static ProcessInfo p(long pid, String name) { return new ProcessInfo(pid, 0, name, 0, 0, 0, 0, null); }

    @Test void typingChromeLeavesOnlyMatchingProcesses() {
        var mixed = List.of(p(1, "chrome.exe"), p(2, "chrome.exe"), p(3, "notepad.exe"));
        assertEquals(2, ProcessList.narrow("chrome", "Browsers", mixed).size());
        assertEquals(0, ProcessList.narrow("chrome", "Editors", List.of(p(3, "notepad.exe"))).size());
    }

    @Test void appNameMatchKeepsAllItsProcessesAndEmptyKeepsEverything() {
        var all = List.of(p(1, "a.exe"), p(2, "b.exe"));
        assertEquals(2, ProcessList.narrow("Chrome", "Google Chrome", all).size());
        assertEquals(2, ProcessList.narrow("", "x", all).size());
    }

    @Test void pidMatches() {
        assertEquals(1, ProcessList.narrow("2", "x", List.of(p(1, "a"), p(2, "b"))).size());
    }
}
