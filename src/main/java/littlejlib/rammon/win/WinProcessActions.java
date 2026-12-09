package littlejlib.rammon.win;

import java.lang.foreign.*;

import static java.lang.foreign.ValueLayout.*;
import static java.nio.charset.StandardCharsets.UTF_16LE;
import static littlejlib.rammon.win.Win32.*;

/// What the window can do to one process, and the shell calls around it.
public final class WinProcessActions {

    static final int TERMINATE = 0x1, QUERY_LIMITED = 0x1000, SHOP_FILEPATH = 2;

    public static boolean end(long pid) {
        try {
            var process = (MemorySegment) OpenProcess.invokeExact(TERMINATE, 0, (int) pid);
            if (process.equals(NULL)) return false;
            var done = (int) TerminateProcess.invokeExact(process, 1);
            var closed = (int) CloseHandle.invokeExact(process);
            return done != 0;
        } catch (Throwable t) { throw fail(t); }
    }

    /// Windows' own mark: ending such a process stops the system.
    public static boolean critical(long pid) {
        try (var a = Arena.ofConfined()) {
            var process = (MemorySegment) OpenProcess.invokeExact(QUERY_LIMITED, 0, (int) pid);
            if (process.equals(NULL)) return false;
            var out = a.allocate(JAVA_INT);
            var ok = (int) IsProcessCritical.invokeExact(process, out);
            var closed = (int) CloseHandle.invokeExact(process);
            return ok != 0 && out.get(JAVA_INT, 0) != 0;
        } catch (Throwable t) { throw fail(t); }
    }

    /// The full path of the program, or null when Windows does not let us ask.
    public static String path(long pid) {
        try (var a = Arena.ofConfined()) {
            var process = (MemorySegment) OpenProcess.invokeExact(QUERY_LIMITED, 0, (int) pid);
            if (process.equals(NULL)) return null;
            var text = a.allocate(2 * 32768L);
            var length = a.allocateFrom(JAVA_INT, 32768);
            var ok = (int) QueryFullProcessImageNameW.invokeExact(process, 0, text, length);
            var closed = (int) CloseHandle.invokeExact(process);
            return ok == 0 ? null : new String(text.asSlice(0, 2L * length.get(JAVA_INT, 0)).toArray(JAVA_BYTE), UTF_16LE);
        } catch (Throwable t) { throw fail(t); }
    }

    public static void fileProperties(String path) {
        try (var a = Arena.ofConfined()) {
            var shown = (int) SHObjectProperties.invokeExact(NULL, SHOP_FILEPATH, wide(a, path), NULL);
        } catch (Throwable t) { throw fail(t); }
    }

    public static void reveal(String path) { open("explorer.exe", "/select,\"" + path + "\""); }

    /// Opens with the registered handler; false when there is none.
    public static boolean open(String program) { return open(program, null); }

    public static boolean open(String program, String parameters) {
        try (var a = Arena.ofConfined()) {
            var args = parameters == null ? NULL : wide(a, parameters);
            var result = (MemorySegment) ShellExecuteW.invokeExact(NULL, wide(a, "open"), wide(a, program), args, NULL, 1);
            return result.address() > 32;
        } catch (Throwable t) { throw fail(t); }
    }

    /// Hands rammon's own unused pages back to Windows.
    public static void trimSelf() {
        try { var trimmed = (int) SetProcessWorkingSetSize.invokeExact(handle(-1L), -1L, -1L); }
        catch (Throwable t) { throw fail(t); }
    }

    /// Closes a tray of an earlier version, which listens on a window of this class.
    public static void closeOldTray() {
        try (var a = Arena.ofConfined()) {
            var window = (MemorySegment) FindWindowW.invokeExact(wide(a, "littlejlib.rammon"), NULL);
            if (!window.equals(NULL)) { var posted = (int) PostMessageW.invokeExact(window, 0x10, 0L, 0L); }
        } catch (Throwable t) { throw fail(t); }
    }
}
