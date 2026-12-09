package littlejlib.rammon.mac;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;

import static java.lang.foreign.ValueLayout.*;

/// A process's memory footprint (what Activity Monitor shows), compressed pages included.
/// macOS answers for the user's own processes only; -1 otherwise.
final class Footprint {

    static final int RUSAGE_INFO_V2 = 2, FOOTPRINT_AT = 72, SIZE = 256;
    static final MethodHandle RUSAGE = find();

    static MethodHandle find() {
        var linker = Linker.nativeLinker();
        return linker.defaultLookup().find("proc_pid_rusage")
            .map(f -> linker.downcallHandle(f, FunctionDescriptor.of(JAVA_INT, JAVA_INT, JAVA_INT, ADDRESS))).orElse(null);
    }

    static long of(long pid) {
        if (RUSAGE == null) return -1;
        try (var a = Arena.ofConfined()) {
            var info = a.allocate(SIZE, 8);
            var failed = (int) RUSAGE.invokeExact((int) pid, RUSAGE_INFO_V2, info);
            return failed == 0 ? info.get(JAVA_LONG, FOOTPRINT_AT) : -1;
        } catch (Throwable t) { throw new IllegalStateException("proc_pid_rusage", t); }
    }
}
