package littlejlib.rammon.picture.win;

import littlejlib.rammon.picture.PhysicalMemory;
import littlejlib.rammon.win.WinMemoryProbe;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.Arrays;

import static java.lang.foreign.ValueLayout.*;
import static java.nio.charset.StandardCharsets.UTF_16LE;
import static littlejlib.rammon.picture.win.Ffm.*;

/** Page-list figures from the Windows performance counters; no elevation needed. */
final class WinPhysicalMemory {

    static final int LARGE = 0x400;
    static final MethodHandle
        Open = fn("pdh", "PdhOpenQueryW", JAVA_INT, ADDRESS, JAVA_LONG, ADDRESS),
        Add = fn("pdh", "PdhAddEnglishCounterW", JAVA_INT, ADDRESS, ADDRESS, JAVA_LONG, ADDRESS),
        Collect = fn("pdh", "PdhCollectQueryData", JAVA_INT, ADDRESS),
        Value = fn("pdh", "PdhGetFormattedCounterValue", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, ADDRESS),
        Close = fn("pdh", "PdhCloseQuery", JAVA_INT, ADDRESS),
        Installed = fn("kernel32", "GetPhysicallyInstalledSystemMemory", JAVA_INT, ADDRESS);

    static final String[] COUNTERS = {"Free & Zero Page List Bytes", "Standby Cache Core Bytes", "Standby Cache Normal Priority Bytes",
        "Standby Cache Reserve Bytes", "Modified Page List Bytes", "Pool Paged Resident Bytes", "System Driver Resident Bytes",
        "System Code Resident Bytes", "System Cache Resident Bytes"};

    static PhysicalMemory read() {
        var stats = new WinMemoryProbe().read();
        var v = counters();
        return new PhysicalMemory(installed(stats.total()), stats.total(), v[0], v[1] + v[2] + v[3], v[4], stats.nonPagedPool(),
            v[5], v[6] + v[7], v[8]);
    }

    static long installed(long fallback) {
        try (var a = Arena.ofConfined()) {
            var kb = a.allocate(JAVA_LONG);
            return (int) Installed.invokeExact(kb) == 0 ? fallback : kb.get(JAVA_LONG, 0) * 1024;
        } catch (Throwable t) { throw fail(t); }
    }

    static long[] counters() {
        try (var a = Arena.ofConfined()) {
            var out = a.allocate(ADDRESS);
            check((int) Open.invokeExact(MemorySegment.NULL, 0L, out));
            var query = out.get(ADDRESS, 0);
            try {
                var handles = new MemorySegment[COUNTERS.length];
                for (var i = 0; i < COUNTERS.length; i++) {
                    check((int) Add.invokeExact(query, a.allocateFrom("\\Memory\\" + COUNTERS[i], UTF_16LE), 0L, out));
                    handles[i] = out.get(ADDRESS, 0);
                }
                check((int) Collect.invokeExact(query));
                var value = a.allocate(16, 8);
                var values = new long[COUNTERS.length];
                Arrays.setAll(values, i -> value(handles[i], value));
                return values;
            } finally { var closed = (int) Close.invokeExact(query); }
        } catch (Throwable t) { throw fail(t); }
    }

    static long value(MemorySegment counter, MemorySegment value) {
        try {
            check((int) Value.invokeExact(counter, LARGE, MemorySegment.NULL, value));
            return value.get(JAVA_LONG, 8);
        } catch (Throwable t) { throw fail(t); }
    }

    static void check(int status) {
        if (status != 0) throw new IllegalStateException("performance counter: " + Integer.toHexString(status));
    }
}
