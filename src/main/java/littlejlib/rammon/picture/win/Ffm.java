package littlejlib.rammon.picture.win;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;

final class Ffm {

    static MethodHandle fn(String library, String name, MemoryLayout result, MemoryLayout... args) {
        return Linker.nativeLinker().downcallHandle(SymbolLookup.libraryLookup(library, Arena.global()).find(name).orElseThrow(),
            FunctionDescriptor.of(result, args));
    }

    static RuntimeException fail(Throwable t) {
        if (t instanceof Error e) throw e;
        return t instanceof RuntimeException r ? r : new IllegalStateException(t);
    }
}
