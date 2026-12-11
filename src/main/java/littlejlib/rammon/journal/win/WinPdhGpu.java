package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.GpuEngine;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.*;

import static java.lang.foreign.ValueLayout.*;
import static java.nio.charset.StandardCharsets.UTF_16LE;

/** Per process GPU use from the "GPU Engine" performance counters: every vendor, no elevation. */
final class WinPdhGpu {

    static final String COUNTER = "\\GPU Engine(*)\\Utilization Percentage";
    static final int FORMAT_DOUBLE = 0x200, MORE_DATA = 0x800007D2, ITEM = 24, VALUE = 16;

    static final MethodHandle OPEN = Native.fn("pdh", "PdhOpenQueryW", JAVA_INT, ADDRESS, JAVA_LONG, ADDRESS).orElseThrow(),
        ADD = Native.fn("pdh", "PdhAddEnglishCounterW", JAVA_INT, JAVA_LONG, ADDRESS, JAVA_LONG, ADDRESS).orElseThrow(),
        COLLECT = Native.fn("pdh", "PdhCollectQueryData", JAVA_INT, JAVA_LONG).orElseThrow(),
        ARRAY = Native.fn("pdh", "PdhGetFormattedCounterArrayW", JAVA_INT, JAVA_LONG, JAVA_INT, ADDRESS, ADDRESS, ADDRESS).orElseThrow(),
        CLOSE = Native.fn("pdh", "PdhCloseQuery", JAVA_INT, JAVA_LONG).orElseThrow();

    /** Utilisation of every engine instance averaged over the given interval. */
    static List<GpuEngine> read(long millis) {
        try (var arena = Arena.ofConfined()) {
            var handle = arena.allocate(JAVA_LONG);
            check((int) OPEN.invokeExact(MemorySegment.NULL, 0L, handle), "open");
            var query = handle.get(JAVA_LONG, 0);
            try {
                var counter = arena.allocate(JAVA_LONG);
                check((int) ADD.invokeExact(query, arena.allocateFrom(COUNTER, UTF_16LE), 0L, counter), "add");
                check((int) COLLECT.invokeExact(query), "collect");
                Thread.sleep(millis);
                check((int) COLLECT.invokeExact(query), "collect");
                return items(arena, counter.get(JAVA_LONG, 0));
            } finally { var ignored = (int) CLOSE.invokeExact(query); }
        } catch (Throwable t) { throw Native.fail(t); }
    }

    static List<GpuEngine> items(Arena arena, long counter) throws Throwable {
        var size = arena.allocate(JAVA_INT);
        var count = arena.allocate(JAVA_INT);
        var status = (int) ARRAY.invokeExact(counter, FORMAT_DOUBLE, size, count, MemorySegment.NULL);
        if (status != MORE_DATA) return List.of();
        var buffer = arena.allocate(size.get(JAVA_INT, 0), 8);
        check((int) ARRAY.invokeExact(counter, FORMAT_DOUBLE, size, count, buffer), "array");
        var list = new ArrayList<GpuEngine>();
        for (var i = 0; i < count.get(JAVA_INT, 0); i++) {
            var at = (long) i * ITEM;
            var name = buffer.get(ADDRESS, at).reinterpret(Long.MAX_VALUE).getString(0, UTF_16LE);
            var percent = buffer.get(JAVA_DOUBLE, at + VALUE);
            parse(name, percent).ifPresent(list::add);
        }
        return list;
    }

    /** `pid_1234_luid_0x00000000_0x0000AB12_phys_0_eng_0_engtype_3D`. */
    static Optional<GpuEngine> parse(String name, double percent) {
        var pid = name.indexOf("pid_");
        var luid = name.indexOf("_luid_");
        var phys = name.indexOf("_phys_");
        var type = name.indexOf("_engtype_");
        if (pid != 0 || luid < 0 || phys < luid || type < 0) return Optional.empty();
        try {
            return Optional.of(new GpuEngine(Long.parseLong(name.substring(4, luid)), name.substring(luid + 6, phys).toUpperCase(Locale.ROOT)
                .replace("0X", "0x"), name.substring(type + 9), percent));
        } catch (NumberFormatException e) { return Optional.empty(); }
    }

    static void check(int status, String what) {
        if (status != 0) throw new IllegalStateException("pdh " + what + ": 0x" + Integer.toHexString(status));
    }
}
