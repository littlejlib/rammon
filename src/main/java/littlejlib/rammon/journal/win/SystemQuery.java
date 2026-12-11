package littlejlib.rammon.journal.win;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.function.Function;

import static java.lang.foreign.ValueLayout.*;

/** NtQuerySystemInformation with a buffer that grows until the answer fits. */
final class SystemQuery {

    static final int LENGTH_MISMATCH = 0xC0000004;

    static final MethodHandle QUERY = Linker.nativeLinker().downcallHandle(
        SymbolLookup.libraryLookup("ntdll", Arena.global()).find("NtQuerySystemInformation").orElseThrow(),
        FunctionDescriptor.of(JAVA_INT, JAVA_INT, ADDRESS, JAVA_INT, ADDRESS));

    final int what;
    int capacity = 1 << 19;

    SystemQuery(int what) { this.what = what; }

    /** For answers whose size the kernel insists on exactly, such as one record per processor. */
    SystemQuery(int what, int capacity) {
        this.what = what;
        this.capacity = capacity;
    }

    <T> T read(Function<MemorySegment, T> parse) {
        try (var arena = Arena.ofConfined()) {
            var needed = arena.allocate(JAVA_INT);
            while (true) {
                var buffer = arena.allocate(capacity, 8);
                var status = (int) QUERY.invokeExact(what, buffer, capacity, needed);
                if (status == 0) return parse.apply(buffer);
                if (status != LENGTH_MISMATCH)
                    throw new IllegalStateException("NtQuerySystemInformation " + what + ": " + Integer.toHexString(status));
                capacity = Math.max(capacity * 2, needed.get(JAVA_INT, 0) + (1 << 16));
            }
        } catch (RuntimeException | Error e) { throw e; }
        catch (Throwable t) { throw new IllegalStateException(t); }
    }
}
