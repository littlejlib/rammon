package littlejlib.rammon.journal;

import java.time.Instant;

public record ProcessInfo(long pid, long parentPid, String name, long privateBytes, long workingSet, long privateWorkingSet,
    int handles, Instant started) {

    public ProcessInfo {
        if (pid < 0 || name == null) throw new IllegalArgumentException("bad process: " + pid + " " + name);
    }
}
