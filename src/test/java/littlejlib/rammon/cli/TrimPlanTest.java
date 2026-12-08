package littlejlib.rammon.cli;

import littlejlib.rammon.journal.ProcessInfo;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class TrimPlanTest {

    static ProcessInfo p(long pid, long parent, String name, int started) {
        return new ProcessInfo(pid, parent, name, 1, 1, 1, 1, Instant.ofEpochSecond(started));
    }

    static final List<ProcessInfo> ALL = List.of(p(1, 0, "explorer.exe", 1), p(2, 1, "terminal.exe", 2), p(3, 2, "shell.exe", 3),
        p(4, 3, "rammon.exe", 4), p(5, 1, "Chat.exe", 5), p(6, 5, "webview.exe", 6), p(7, 5, "older.exe", 1), p(8, 1, "editor.exe", 7));

    static Set<Long> chosen(String app, long front, Set<String> never) {
        var found = new TreeSet<Long>();
        TrimPlan.of(ALL, app, front, 4, never).chosen().forEach(x -> found.add(x.pid()));
        return found;
    }

    @Test void takesChildrenButNotAReusedParentId() { assertEquals(Set.of(5L, 6L), chosen("chat", 8, Set.of())); }

    @Test void leavesTheAppInFront() { assertEquals(Set.of(), chosen("chat", 5, Set.of())); }

    @Test void leavesTheTerminalInUse() { assertEquals(Set.of(), chosen("terminal", 0, Set.of())); }

    @Test void leavesSystemAndNeverListed() {
        assertEquals(Set.of(), chosen("explorer", 0, Set.of()));
        assertEquals(Set.of(), chosen("chat", 0, Set.of("chat")));
    }
}
