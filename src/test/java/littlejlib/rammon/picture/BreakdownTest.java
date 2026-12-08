package littlejlib.rammon.picture;

import littlejlib.rammon.journal.ProcessInfo;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class BreakdownTest {

    static final long GB = 1L << 30;

    static ProcessInfo process(long pid, long parent, String name, long bytes, long started) {
        return new ProcessInfo(pid, parent, name, bytes, bytes, bytes, 1, Instant.ofEpochSecond(started));
    }

    @Test void blocksAddUpToInstalledRamAndHelpersSitUnderTheirApp() {
        var processes = List.of(process(10, 1, "chat.exe", GB, 1), process(11, 10, "msedgewebview2.exe", GB, 2),
            process(12, 11, "msedgewebview2.exe", GB, 3), process(13, 99, "other.exe", GB, 1));
        var tree = Breakdown.of(new PhysicalMemory(16 * GB, 15 * GB, GB, 2 * GB, 0, GB, GB, GB, 0), processes, p -> p.name());
        assertEquals(16 * GB, tree.bytes());
        var apps = tree.children().stream().filter(n -> n.label().equals("Apps")).findFirst().orElseThrow();
        assertEquals(List.of("chat", "other"), apps.children().stream().map(Node::label).toList());
    }

    @Test void layoutFillsTheAreaWithoutOverrunning() {
        var nodes = List.of(Node.leaf("a", 6, Kind.APPS, ""), Node.leaf("b", 3, Kind.APPS, ""), Node.leaf("c", 1, Kind.APPS, ""));
        var rects = Squarify.layout(nodes, new Rect(0, 0, 100, 50));
        assertEquals(5000, rects.stream().mapToDouble(r -> r.w() * r.h()).sum(), 0.01);
        assertTrue(rects.stream().allMatch(r -> r.x() + r.w() < 100.01 && r.y() + r.h() < 50.01));
    }
}
