package littlejlib.rammon.picture.win;

import littlejlib.rammon.journal.ProcessInfo;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;

import static java.lang.foreign.ValueLayout.*;
import static java.nio.charset.StandardCharsets.UTF_16LE;
import static littlejlib.rammon.picture.win.Ffm.*;

/** Browser-style apps say each process's job in its --type switch. Only that word is kept; the command line is dropped at once. */
final class WinProcessRole {

    static final int QUERY_LIMITED = 0x1000, COMMAND_LINE = 60;
    static final MethodHandle
        Open = fn("kernel32", "OpenProcess", ADDRESS, JAVA_INT, JAVA_INT, JAVA_INT),
        Close = fn("kernel32", "CloseHandle", JAVA_INT, ADDRESS),
        Query = fn("ntdll", "NtQueryInformationProcess", JAVA_INT, ADDRESS, JAVA_INT, ADDRESS, JAVA_INT, ADDRESS);

    static String of(ProcessInfo p) {
        var line = commandLine(p.pid());
        var at = line.indexOf(" --type=");
        if (at < 0) return "main";
        var end = line.indexOf(' ', at + 8);
        return name(line.substring(at + 8, end < 0 ? line.length() : end), line.contains(" --extension-process"));
    }

    static String name(String type, boolean extension) {
        return switch (type.replace("\"", "")) {
            case "renderer" -> extension ? "extensions" : "pages";
            case "gpu-process" -> "graphics";
            case "utility" -> "services";
            default -> "other";
        };
    }

    /** Empty when Windows will not tell, as for processes of the system or another user. */
    static String commandLine(long pid) {
        try (var a = Arena.ofConfined()) {
            var process = (MemorySegment) Open.invokeExact(QUERY_LIMITED, 0, (int) pid);
            if (process.equals(MemorySegment.NULL)) return "";
            try {
                var buffer = a.allocate(1 << 16, 8);
                var status = (int) Query.invokeExact(process, COMMAND_LINE, buffer, 1 << 16, MemorySegment.NULL);
                if (status != 0) return "";
                var length = Short.toUnsignedInt(buffer.get(JAVA_SHORT, 0));
                var start = buffer.get(ADDRESS, 8).address() - buffer.address();
                return new String(buffer.asSlice(start, length).toArray(JAVA_BYTE), UTF_16LE);
            } finally { var closed = (int) Close.invokeExact(process); }
        } catch (Throwable t) { throw fail(t); }
    }
}
