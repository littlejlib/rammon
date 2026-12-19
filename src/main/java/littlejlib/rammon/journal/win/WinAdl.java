package littlejlib.rammon.journal.win;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.Optional;

import static java.lang.foreign.ValueLayout.*;

/**
 * Temperatures from AMD's driver library (atiadlxx.dll), with no elevation. On a Ryzen with built-in graphics this includes the
 * processor die itself. Sensor numbers are those of ADL_PMLOG_SENSORS in AMD's adl_defines.h.
 */
final class WinAdl {

    static final int SENSORS = 256, HEADER = 4, RECORD = 8, EDGE = 8, GRAPHICS = 28, CPU = 32, CONNECTED_ONLY = 1;

    static final Optional<MethodHandle> CREATE = Native.fn("atiadlxx", "ADL2_Main_Control_Create", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS),
        COUNT = Native.fn("atiadlxx", "ADL2_Adapter_NumberOfAdapters_Get", JAVA_INT, ADDRESS, ADDRESS),
        QUERY = Native.fn("atiadlxx", "ADL2_New_QueryPMLogData_Get", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS);

    static MemorySegment context;
    static int adapter = -1;
    static boolean absent;

    /** {processor die, graphics} in C; -1 where not reported. */
    static synchronized int[] read() {
        var none = new int[] {-1, -1};
        if (absent || CREATE.isEmpty() || COUNT.isEmpty() || QUERY.isEmpty()) return none;
        try (var arena = Arena.ofConfined()) {
            if (context == null && !open(arena)) {
                absent = true;
                return none;
            }
            var out = arena.allocate(HEADER + SENSORS * RECORD, 4);
            if ((int) QUERY.get().invokeExact(context, adapter, out) != 0) return none;
            var graphics = sensor(out, GRAPHICS);
            return new int[] {sensor(out, CPU), graphics >= 0 ? graphics : sensor(out, EDGE)};
        } catch (Throwable t) { throw Native.fail(t); }
    }

    /** ADL asks for an allocator; the C runtime's malloc is one. The context stays open for the life of the process. */
    static boolean open(Arena arena) throws Throwable {
        var malloc = SymbolLookup.libraryLookup("ucrtbase", Arena.global()).find("malloc").orElseThrow();
        var made = arena.allocate(ADDRESS);
        if ((int) CREATE.get().invokeExact(malloc, CONNECTED_ONLY, made) != 0) return false;
        var opened = made.get(ADDRESS, 0);
        var n = arena.allocate(JAVA_INT);
        if ((int) COUNT.get().invokeExact(opened, n) != 0) return false;
        var out = arena.allocate(HEADER + SENSORS * RECORD, 4);
        for (var i = 0; i < n.get(JAVA_INT, 0); i++) {
            if ((int) QUERY.get().invokeExact(opened, i, out) != 0 || sensor(out, CPU) < 0 && sensor(out, GRAPHICS) < 0 && sensor(out, EDGE) < 0) continue;
            adapter = i;
            context = opened;
            return true;
        }
        return false;
    }

    static int sensor(MemorySegment out, int id) {
        var at = HEADER + (long) id * RECORD;
        var value = out.get(JAVA_INT, at + 4);
        return out.get(JAVA_INT, at) != 0 && value > 0 && value < 150 ? value : -1;
    }
}
