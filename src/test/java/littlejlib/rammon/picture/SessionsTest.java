package littlejlib.rammon.picture;

import littlejlib.rammon.journal.ProcessInfo;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static littlejlib.rammon.picture.BreakdownTest.GB;
import static littlejlib.rammon.picture.BreakdownTest.process;
import static org.junit.jupiter.api.Assertions.*;

class SessionsTest {

    @Test void eachSessionTakesWhatItStartedAndNestedSessionsStayApart() {
        List<ProcessInfo> processes = List.of(process(10, 1, "claude.exe", GB, 1), process(11, 10, "bash.exe", GB, 2),
            process(12, 11, "claude.exe", GB, 3), process(13, 1, "bash.exe", GB, 1));
        var apps = Apps.group(processes, p -> "main", Map.of(10L, "first", 12L, "second"));
        assertEquals(4 * GB, apps.bytes());
        var claude = apps.children().stream().filter(n -> n.label().equals("claude")).findFirst().orElseThrow();
        assertEquals(List.of("first", "second"), claude.children().stream().map(Node::label).toList());
        assertEquals(2 * GB, claude.children().getFirst().bytes());
    }
}
