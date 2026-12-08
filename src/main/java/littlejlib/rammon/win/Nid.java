package littlejlib.rammon.win;

import java.lang.foreign.*;
import java.nio.charset.StandardCharsets;

import static java.lang.foreign.ValueLayout.*;

/// NOTIFYICONDATAW, the 976-byte 64-bit layout.
final class Nid {

    static final int SIZE = 976, HWND = 8, UID = 16, FLAGS = 20, CALLBACK = 24, ICON = 32, TIP = 40, VERSION = 816, TIP_CHARS = 128;
    static final int NIM_ADD = 0, NIM_MODIFY = 1, NIM_DELETE = 2, NIM_SETFOCUS = 3, NIM_SETVERSION = 4,
        NIF_MESSAGE = 0x1, NIF_ICON = 0x2, NIF_TIP = 0x4, NIF_SHOWTIP = 0x80;

    final MemorySegment s = Arena.ofAuto().allocate(SIZE, 8);

    Nid(MemorySegment hwnd, int callback) {
        s.set(JAVA_INT, 0, SIZE);
        s.set(ADDRESS, HWND, hwnd);
        s.set(JAVA_INT, UID, 1);
        s.set(JAVA_INT, CALLBACK, callback);
        s.set(JAVA_INT, VERSION, 4);
    }

    Nid icon(MemorySegment icon) { s.set(ADDRESS, ICON, icon); return this; }

    Nid tip(String text) {
        var bytes = (text.length() < TIP_CHARS ? text : text.substring(0, TIP_CHARS - 1)).getBytes(StandardCharsets.UTF_16LE);
        MemorySegment.copy(MemorySegment.ofArray(bytes), 0, s, TIP, bytes.length);
        s.set(JAVA_SHORT, TIP + bytes.length, (short) 0);
        return this;
    }

    boolean send(int message, int flags) {
        s.set(JAVA_INT, FLAGS, flags);
        try { return (int) Win32.Shell_NotifyIconW.invokeExact(message, s) != 0; }
        catch (Throwable t) { throw Win32.fail(t); }
    }
}
