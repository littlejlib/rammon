package littlejlib.rammon.journal.win;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;

/** One downcall handle by library and name, or empty when the library or the function is not on this machine. */
final class Native {

    static java.util.Optional<MethodHandle> fn(String library, String name, MemoryLayout result, MemoryLayout... args) {
        try {
            return SymbolLookup.libraryLookup(library, Arena.global()).find(name)
                .map(s -> Linker.nativeLinker().downcallHandle(s, FunctionDescriptor.of(result, args)));
        } catch (IllegalArgumentException missing) { return java.util.Optional.empty(); }
    }

    static RuntimeException fail(Throwable t) {
        if (t instanceof Error e) throw e;
        return t instanceof RuntimeException r ? r : new IllegalStateException(t);
    }
}
