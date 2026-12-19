package littlejlib.rammon.win;

import java.io.*;
import java.lang.foreign.*;
import java.time.Duration;

import static java.lang.foreign.ValueLayout.*;
import static java.nio.charset.StandardCharsets.UTF_16LE;

/// Says why the tray could not start. The tray's errors go to a file, so without this it would end without a word.
public final class StartTrouble {

    static final int ICON_ERROR = 0x10, TO_FRONT = 0x10000;
    /// The box goes away by itself, because a program may have started rammon and nobody be there to click.
    static final Duration SHOWN = Duration.ofMinutes(1);

    public static String text(Throwable t, File log) {
        return "rammon could not start: " + t + "\n\nThe details are in " + log + "\nNewest version: https://github.com/littlejlib/rammon/releases/latest";
    }

    /// On the console, and where there is no console window (the Start menu, the start at sign-in) in a box too.
    public static void tell(PrintStream console, Throwable t, File log) {
        console.println(text(t, log));
        console.flush();
        try {
            var window = (MemorySegment) handle("kernel32", "GetConsoleWindow", FunctionDescriptor.of(ADDRESS)).invokeExact();
            if (window.address() == 0) Thread.ofPlatform().daemon().start(() -> box(text(t, log))).join(SHOWN);
        } catch (Throwable noBox) { noBox.printStackTrace(); }
    }

    static void box(String text) {
        try (var a = Arena.ofConfined()) {
            var ignored = (int) handle("user32", "MessageBoxW", FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS, ADDRESS, JAVA_INT))
                .invokeExact(MemorySegment.NULL, a.allocateFrom(text, UTF_16LE), a.allocateFrom("rammon", UTF_16LE), ICON_ERROR | TO_FRONT);
        } catch (Throwable t) { t.printStackTrace(); }
    }

    static java.lang.invoke.MethodHandle handle(String library, String name, FunctionDescriptor shape) {
        return Linker.nativeLinker().downcallHandle(SymbolLookup.libraryLookup(library, Arena.global()).find(name).orElseThrow(), shape);
    }
}
