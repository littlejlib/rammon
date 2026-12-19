package littlejlib.rammon.journal.win;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.*;

import static java.lang.foreign.ValueLayout.*;
import static java.nio.charset.StandardCharsets.UTF_16LE;

/** Windows performance counters through PDH: wildcard counters read over an interval, one name-to-value map per counter. */
final class WinPdh {

    static final int FORMAT_DOUBLE = 0x200, MORE_DATA = 0x800007D2, ITEM = 24, VALUE = 16;

    static final MethodHandle OPEN = Native.fn("pdh", "PdhOpenQueryW", JAVA_INT, ADDRESS, JAVA_LONG, ADDRESS).orElseThrow(),
        ADD = Native.fn("pdh", "PdhAddEnglishCounterW", JAVA_INT, JAVA_LONG, ADDRESS, JAVA_LONG, ADDRESS).orElseThrow(),
        COLLECT = Native.fn("pdh", "PdhCollectQueryData", JAVA_INT, JAVA_LONG).orElseThrow(),
        ARRAY = Native.fn("pdh", "PdhGetFormattedCounterArrayW", JAVA_INT, JAVA_LONG, JAVA_INT, ADDRESS, ADDRESS, ADDRESS).orElseThrow(),
        CLOSE = Native.fn("pdh", "PdhCloseQuery", JAVA_INT, JAVA_LONG).orElseThrow();

    /** Each counter's value per instance, averaged over `millis` (rate counters need the interval). */
    static List<Map<String, Double>> read(long millis, String... paths) { return read(millis, true, paths); }

    /** The same, with an empty map for a counter this machine does not have. */
    static List<Map<String, Double>> available(long millis, String... paths) { return read(millis, false, paths); }

    static List<Map<String, Double>> read(long millis, boolean all, String... paths) {
        try (var arena = Arena.ofConfined()) {
            var handle = arena.allocate(JAVA_LONG);
            check((int) OPEN.invokeExact(MemorySegment.NULL, 0L, handle), "open");
            var query = handle.get(JAVA_LONG, 0);
            try {
                var counters = new long[paths.length];
                for (var i = 0; i < paths.length; i++) {
                    var counter = arena.allocate(JAVA_LONG);
                    var status = (int) ADD.invokeExact(query, arena.allocateFrom(paths[i], UTF_16LE), 0L, counter);
                    if (all) check(status, "add " + paths[i]);
                    counters[i] = status == 0 ? counter.get(JAVA_LONG, 0) : 0;
                }
                if (Arrays.stream(counters).allMatch(c -> c == 0)) return Arrays.stream(paths).map(p -> Map.<String, Double>of()).toList();
                check((int) COLLECT.invokeExact(query), "collect");
                Thread.sleep(millis);
                check((int) COLLECT.invokeExact(query), "collect");
                var out = new ArrayList<Map<String, Double>>();
                for (var c : counters) out.add(c == 0 ? Map.of() : items(arena, c));
                return out;
            } finally { var ignored = (int) CLOSE.invokeExact(query); }
        } catch (Throwable t) { throw Native.fail(t); }
    }

    static Map<String, Double> items(Arena arena, long counter) throws Throwable {
        var size = arena.allocate(JAVA_INT);
        var count = arena.allocate(JAVA_INT);
        var status = (int) ARRAY.invokeExact(counter, FORMAT_DOUBLE, size, count, MemorySegment.NULL);
        if (status != MORE_DATA) return Map.of();
        var buffer = arena.allocate(size.get(JAVA_INT, 0), 8);
        check((int) ARRAY.invokeExact(counter, FORMAT_DOUBLE, size, count, buffer), "array");
        var map = new LinkedHashMap<String, Double>();
        for (var i = 0; i < count.get(JAVA_INT, 0); i++) {
            var at = (long) i * ITEM;
            map.put(buffer.get(ADDRESS, at).reinterpret(Long.MAX_VALUE).getString(0, UTF_16LE), buffer.get(JAVA_DOUBLE, at + VALUE));
        }
        return map;
    }

    static void check(int status, String what) {
        if (status != 0) throw new IllegalStateException("pdh " + what + ": 0x" + Integer.toHexString(status));
    }
}
