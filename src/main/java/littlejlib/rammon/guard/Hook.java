package littlejlib.rammon.guard;

import java.nio.file.Path;

/// The UserPromptSubmit hook: silent below the soft level, one line above it, silent when the status is missing or old.
public final class Hook {

    public static final long MAX_AGE_MS = 3 * 60_000;

    public static String line(Path status, long nowMs) {
        var n = GuardStatus.readNumbers(status);
        if (n.isEmpty()) return "";
        var v = n.get();
        if (nowMs - v[0] > MAX_AGE_MS || v[1] < v[2]) return "";
        return "RAM at " + v[1] + "%: trim in progress; avoid starting heavy builds or extra sessions; close sessions you do not need.";
    }
}
