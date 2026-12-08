package littlejlib.rammon.win;

import littlejlib.rammon.*;

import java.lang.foreign.*;

import static java.lang.foreign.ValueLayout.*;
import static littlejlib.rammon.win.Win32.*;

/// GetPerformanceInfo: one cheap call for physical, commit and kernel pool, counted in pages.
public final class WinMemoryProbe implements MemoryProbe {

    static final int SIZE = 104, COMMIT_TOTAL = 8, COMMIT_LIMIT = 16, PHYSICAL_TOTAL = 32, PHYSICAL_AVAILABLE = 40,
        KERNEL_PAGED = 64, KERNEL_NONPAGED = 72, PAGE_SIZE = 80;

    final MemorySegment info = Arena.ofAuto().allocate(SIZE, 8);

    @Override public MemoryStats read() {
        try {
            if ((int) K32GetPerformanceInfo.invokeExact(info, SIZE) == 0) throw new IllegalStateException("GetPerformanceInfo failed");
        } catch (Throwable t) { throw fail(t); }
        return new MemoryStats(bytes(PHYSICAL_TOTAL), bytes(PHYSICAL_AVAILABLE), bytes(COMMIT_TOTAL), bytes(COMMIT_LIMIT),
            bytes(KERNEL_PAGED), bytes(KERNEL_NONPAGED));
    }

    long bytes(int offset) { return info.get(JAVA_LONG, offset) * info.get(JAVA_LONG, PAGE_SIZE); }
}
