package littlejlib.rammon.win;

import littlejlib.rammon.Trimmer;
import littlejlib.rammon.cleanup.TrimMarks;

import java.lang.foreign.*;
import java.time.Instant;

import static java.lang.foreign.ValueLayout.*;
import static littlejlib.rammon.win.Win32.*;

/// EmptyWorkingSet: the process keeps all its memory, and pages come back when it touches them.
public final class WinTrimmer implements Trimmer {

    static final int SET_QUOTA = 0x100, QUERY_LIMITED = 0x1000;

    @Override public boolean trim(long pid) {
        try {
            var process = (MemorySegment) OpenProcess.invokeExact(SET_QUOTA | QUERY_LIMITED, 0, (int) pid);
            if (process.equals(NULL)) return false;
            var done = (int) K32EmptyWorkingSet.invokeExact(process);
            var closed = (int) CloseHandle.invokeExact(process);
            if (done != 0) TrimMarks.add(TrimMarks.file(), pid, Instant.now());
            return done != 0;
        } catch (Throwable t) { throw fail(t); }
    }

    @Override public long foregroundPid() {
        try (var a = Arena.ofConfined()) {
            var window = (MemorySegment) GetForegroundWindow.invokeExact();
            if (window.equals(NULL)) return 0;
            var pid = a.allocate(JAVA_INT);
            var thread = (int) GetWindowThreadProcessId.invokeExact(window, pid);
            return pid.get(JAVA_INT, 0);
        } catch (Throwable t) { throw fail(t); }
    }
}
