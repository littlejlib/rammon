package littlejlib.rammon.journal.win;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.*;

import static java.lang.foreign.ValueLayout.*;

/** Temperature, power and clocks of NVIDIA cards from NVML, which ships with the driver. Empty where there is none. */
final class WinNvml {

    /** temperature in C, power in mW, graphics clock and its maximum in MHz. */
    record Sensors(int tempC, int milliWatts, int mhz, int maxMhz) {}

    static final Optional<MethodHandle> INIT = Native.fn("nvml", "nvmlInit_v2", JAVA_INT),
        COUNT = Native.fn("nvml", "nvmlDeviceGetCount_v2", JAVA_INT, ADDRESS),
        HANDLE = Native.fn("nvml", "nvmlDeviceGetHandleByIndex_v2", JAVA_INT, JAVA_INT, ADDRESS),
        TEMP = Native.fn("nvml", "nvmlDeviceGetTemperature", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS),
        POWER = Native.fn("nvml", "nvmlDeviceGetPowerUsage", JAVA_INT, ADDRESS, ADDRESS),
        CLOCK = Native.fn("nvml", "nvmlDeviceGetClockInfo", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS),
        MAX_CLOCK = Native.fn("nvml", "nvmlDeviceGetMaxClockInfo", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS);

    static final int GPU_SENSOR = 0, GRAPHICS_CLOCK = 0;

    static List<Sensors> read() {
        if (INIT.isEmpty() || MAX_CLOCK.isEmpty()) return List.of();
        try (var arena = Arena.ofConfined()) {
            if ((int) INIT.get().invokeExact() != 0) return List.of();
            var n = arena.allocate(JAVA_INT);
            if ((int) COUNT.get().invokeExact(n) != 0) return List.of();
            var list = new ArrayList<Sensors>();
            for (var i = 0; i < n.get(JAVA_INT, 0); i++) {
                var h = arena.allocate(ADDRESS);
                if ((int) HANDLE.get().invokeExact(i, h) != 0) continue;
                var device = h.get(ADDRESS, 0);
                list.add(new Sensors(value(arena, device, TEMP.get(), GPU_SENSOR), value(arena, device, POWER.get(), -1),
                    value(arena, device, CLOCK.get(), GRAPHICS_CLOCK), value(arena, device, MAX_CLOCK.get(), GRAPHICS_CLOCK)));
            }
            return list;
        } catch (Throwable t) { throw Native.fail(t); }
    }

    /** One unsigned answer; `kind` is the sensor or clock selector, or -1 for a call that takes none. */
    static int value(Arena arena, MemorySegment device, MethodHandle fn, int kind) throws Throwable {
        var out = arena.allocate(JAVA_INT);
        var status = kind < 0 ? (int) fn.invokeExact(device, out) : (int) fn.invokeExact(device, kind, out);
        return status == 0 ? out.get(JAVA_INT, 0) : -1;
    }
}
