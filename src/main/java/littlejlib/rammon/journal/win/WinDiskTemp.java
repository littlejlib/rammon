package littlejlib.rammon.journal.win;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.*;

import static java.lang.foreign.ValueLayout.*;
import static java.nio.charset.StandardCharsets.UTF_16LE;

/** Temperature of each physical disk that reports one. The drive is opened with no access rights, so no elevation is needed. */
public final class WinDiskTemp {

    static final int QUERY_PROPERTY = 0x002D1400, DEVICE_TEMPERATURE = 52, SHARE_READ_WRITE = 3, OPEN_EXISTING = 3, DRIVES = 16;

    static final MethodHandle CREATE = Native.fn("kernel32", "CreateFileW", JAVA_LONG, ADDRESS, JAVA_INT, JAVA_INT, ADDRESS, JAVA_INT, JAVA_INT, JAVA_LONG).orElseThrow(),
        CONTROL = Native.fn("kernel32", "DeviceIoControl", JAVA_INT, JAVA_LONG, JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, ADDRESS).orElseThrow(),
        CLOSE = Native.fn("kernel32", "CloseHandle", JAVA_INT, JAVA_LONG).orElseThrow();

    /** Disk number to degrees C; disks that do not report are left out. */
    public static Map<Integer, Integer> read() {
        var out = new LinkedHashMap<Integer, Integer>();
        try (var arena = Arena.ofConfined()) {
            for (var drive = 0; drive < DRIVES; drive++) {
                var name = arena.allocateFrom("\\\\.\\PhysicalDrive" + drive, UTF_16LE);
                var handle = (long) CREATE.invokeExact(name, 0, SHARE_READ_WRITE, MemorySegment.NULL, OPEN_EXISTING, 0, 0L);
                if (handle == -1L) continue;
                try {
                    var temp = temperature(arena, handle);
                    if (temp.isPresent()) out.put(drive, temp.getAsInt());
                } finally { var ignored = (int) CLOSE.invokeExact(handle); }
            }
        } catch (Throwable t) { throw Native.fail(t); }
        return out;
    }

    static OptionalInt temperature(Arena arena, long handle) throws Throwable {
        var query = arena.allocate(12, 4);
        query.set(JAVA_INT, 0, DEVICE_TEMPERATURE);
        var answer = arena.allocate(512, 8);
        var returned = arena.allocate(JAVA_INT);
        var ok = (int) CONTROL.invokeExact(handle, QUERY_PROPERTY, query, 12, answer, 512, returned, MemorySegment.NULL);
        if (ok == 0 || returned.get(JAVA_INT, 0) < 40 || answer.get(JAVA_SHORT, 12) == 0) return OptionalInt.empty();
        var celsius = answer.get(JAVA_SHORT, 26);
        return celsius > 0 && celsius < 150 ? OptionalInt.of(celsius) : OptionalInt.empty();
    }
}
