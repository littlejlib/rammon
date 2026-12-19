package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.GpuSensors;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.*;

import static java.lang.foreign.ValueLayout.*;

/** Temperature, power, clocks, memory and slow-down reasons of NVIDIA cards from NVML, which ships with the driver. Empty where there is none. */
final class WinNvml {

    static final Optional<MethodHandle> INIT = Native.fn("nvml", "nvmlInit_v2", JAVA_INT),
        COUNT = Native.fn("nvml", "nvmlDeviceGetCount_v2", JAVA_INT, ADDRESS),
        HANDLE = Native.fn("nvml", "nvmlDeviceGetHandleByIndex_v2", JAVA_INT, JAVA_INT, ADDRESS),
        TEMP = Native.fn("nvml", "nvmlDeviceGetTemperature", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS),
        LIMIT = Native.fn("nvml", "nvmlDeviceGetTemperatureThreshold", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS),
        POWER = Native.fn("nvml", "nvmlDeviceGetPowerUsage", JAVA_INT, ADDRESS, ADDRESS),
        CLOCK = Native.fn("nvml", "nvmlDeviceGetClockInfo", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS),
        MAX_CLOCK = Native.fn("nvml", "nvmlDeviceGetMaxClockInfo", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS),
        REASONS = Native.fn("nvml", "nvmlDeviceGetCurrentClocksThrottleReasons", JAVA_INT, ADDRESS, ADDRESS),
        MEMORY = Native.fn("nvml", "nvmlDeviceGetMemoryInfo", JAVA_INT, ADDRESS, ADDRESS);

    static final int GPU_SENSOR = 0, GRAPHICS_CLOCK = 0, SLOWDOWN = 1, NO_KIND = -1;

    static List<GpuSensors> read() {
        return each((arena, device) -> {
            var memory = arena.allocate(24, 8);
            var known = MEMORY.isPresent() && (int) MEMORY.get().invokeExact(device, memory) == 0;
            return new GpuSensors(value(arena, device, TEMP, GPU_SENSOR), value(arena, device, POWER, NO_KIND),
                value(arena, device, CLOCK, GRAPHICS_CLOCK), value(arena, device, MAX_CLOCK, GRAPHICS_CLOCK), value(arena, device, LIMIT, SLOWDOWN),
                reasons(arena, device), known ? memory.get(JAVA_LONG, 0) : -1, known ? memory.get(JAVA_LONG, 8) : -1);
        });
    }

    /** Only the temperatures, for a loop that asks every second. */
    static List<Integer> temperatures() { return each((arena, device) -> value(arena, device, TEMP, GPU_SENSOR)); }

    static <T> List<T> each(PerDevice<T> read) {
        if (INIT.isEmpty() || COUNT.isEmpty() || HANDLE.isEmpty()) return List.of();
        try (var arena = Arena.ofConfined()) {
            if ((int) INIT.get().invokeExact() != 0) return List.of();
            var n = arena.allocate(JAVA_INT);
            if ((int) COUNT.get().invokeExact(n) != 0) return List.of();
            var list = new ArrayList<T>();
            for (var i = 0; i < n.get(JAVA_INT, 0); i++) {
                var h = arena.allocate(ADDRESS);
                if ((int) HANDLE.get().invokeExact(i, h) == 0) list.add(read.of(arena, h.get(ADDRESS, 0)));
            }
            return list;
        } catch (Throwable t) { throw Native.fail(t); }
    }

    interface PerDevice<T> { T of(Arena arena, MemorySegment device) throws Throwable; }

    static long reasons(Arena arena, MemorySegment device) throws Throwable {
        if (REASONS.isEmpty()) return 0;
        var out = arena.allocate(JAVA_LONG);
        return (int) REASONS.get().invokeExact(device, out) == 0 ? out.get(JAVA_LONG, 0) : 0;
    }

    /** One unsigned answer; `kind` is the sensor, clock or threshold selector, or NO_KIND for a call that takes none. */
    static int value(Arena arena, MemorySegment device, Optional<MethodHandle> fn, int kind) throws Throwable {
        if (fn.isEmpty()) return -1;
        var out = arena.allocate(JAVA_INT);
        var status = kind == NO_KIND ? (int) fn.get().invokeExact(device, out) : (int) fn.get().invokeExact(device, kind, out);
        return status == 0 ? out.get(JAVA_INT, 0) : -1;
    }
}
