package littlejlib.rammon.guard;

import littlejlib.rammon.journal.Brief;
import littlejlib.rammon.journal.HeatAdvice;

import java.nio.file.Path;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/// The UserPromptSubmit hook: one line about the whole PC, and one more when RAM is above the level at which rammon trims.
/// Silent when the tray has not written anything for a while: an old figure is worse than none.
public final class Hook {

    public static final long MAX_AGE_MS = 3 * 60_000;

    public static String line(Path status, long nowMs) {
        var dir = status.toAbsolutePath().getParent();
        var pc = Brief.read(dir, nowMs, MAX_AGE_MS);
        return Stream.of(pc, ram(status, nowMs, pc.isEmpty() ? "starting heavy builds or extra sessions" : "extra sessions"), pc.isEmpty() ? HeatAdvice.read(dir, nowMs, MAX_AGE_MS) : "").filter(s -> !s.isEmpty()).collect(Collectors.joining("\n"));
    }

    /// Whether a heavy build may start is the first line's business where there is one.
    static String ram(Path status, long nowMs, String avoid) {
        var n = GuardStatus.readNumbers(status);
        if (n.isEmpty()) return "";
        var v = n.get();
        if (nowMs - v[0] > MAX_AGE_MS || v[1] < v[2]) return "";
        return "RAM at " + v[1] + "%: trim in progress; avoid " + avoid + "; close sessions you do not need.";
    }
}
