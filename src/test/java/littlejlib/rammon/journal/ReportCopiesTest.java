package littlejlib.rammon.journal;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ReportCopiesTest {

    static final Instant T = Instant.parse("2026-12-11T10:00:00Z");

    @Test void many_copies_and_restart_notice() {
        var many = new AppUse("webview.exe", 20, 1, 1, 1, T);
        var few = new AppUse("tiny.exe", 2, 1, 1, 1, T);
        var s = new Sample(T, 16L << 30, 1, 1, 1, 1, 1, 50_000, T, 1, List.of(many, few));
        var text = Report.write(List.of(s), Rules.check(List.of(s)));
        assertTrue(text.contains("many copies at once") && text.contains("webview.exe (20)"));
        assertFalse(text.contains("tiny.exe (2)"));
        assertTrue(text.contains("Restart suggested"));
        var calm = new Sample(T, 16L << 30, 1, 1, 1, 1, 1, 4_000, T, 1, List.of(few));
        assertFalse(Report.write(List.of(calm), List.of()).contains("Restart suggested"));
    }
}
