package littlejlib.rammon.win;

import littlejlib.rammon.AudioProbe;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.UUID;

import static java.lang.foreign.ValueLayout.*;
import static littlejlib.rammon.win.Win32.*;

/// Core Audio through its COM vtables: any active session on any active playback or capture device.
/// A failure counts as active, so that nothing is trimmed when we cannot tell.
public final class WinAudioProbe implements AudioProbe {

    static final MethodHandle
        CoInitializeEx = fn(lib("ole32"), "CoInitializeEx", I, P, I),
        CoCreateInstance = fn(lib("ole32"), "CoCreateInstance", I, P, P, I, P, P),
        OUT = method(P),
        AT = method(I, P),
        ENDPOINTS = method(I, I, P),
        ACTIVATE = method(P, I, P, P);

    static final int ALL_FLOWS = 2, ACTIVE_DEVICE = 1, CLSCTX_ALL = 23, SESSION_ACTIVE = 1;

    /// A vtable method: the function pointer, then `this`, then the arguments.
    static MethodHandle method(MemoryLayout... args) {
        var all = new MemoryLayout[args.length + 1];
        all[0] = ADDRESS;
        System.arraycopy(args, 0, all, 1, args.length);
        return LINKER.downcallHandle(FunctionDescriptor.of(JAVA_INT, all));
    }

    static MemorySegment slot(MemorySegment object, int index) {
        var table = object.reinterpret(8).get(ADDRESS, 0).reinterpret((index + 1) * 8L);
        return table.getAtIndex(ADDRESS, index);
    }

    static MemorySegment guid(Arena a, String text) {
        var u = UUID.fromString(text);
        var g = a.allocate(16, 8);
        var high = u.getMostSignificantBits();
        g.set(JAVA_INT, 0, (int) (high >>> 32));
        g.set(JAVA_SHORT, 4, (short) (high >>> 16));
        g.set(JAVA_SHORT, 6, (short) high);
        for (var i = 0; i < 8; i++) g.set(JAVA_BYTE, 8 + i, (byte) (u.getLeastSignificantBits() >>> 56 - 8 * i));
        return g;
    }

    static void check(int result) {
        if (result < 0) throw new IllegalStateException("Core Audio error 0x" + Integer.toHexString(result));
    }

    static MemorySegment out(Arena a, MemorySegment object, int index) throws Throwable {
        var to = a.allocate(ADDRESS);
        check((int) OUT.invokeExact(slot(object, index), object, to));
        return to.get(ADDRESS, 0);
    }

    static MemorySegment at(Arena a, MemorySegment object, int index, int i) throws Throwable {
        var to = a.allocate(ADDRESS);
        check((int) AT.invokeExact(slot(object, index), object, i, to));
        return to.get(ADDRESS, 0);
    }

    static int number(Arena a, MemorySegment object, int index) throws Throwable {
        var to = a.allocate(JAVA_INT);
        check((int) OUT.invokeExact(slot(object, index), object, to));
        return to.get(JAVA_INT, 0);
    }

    @Override public boolean active() {
        try (var a = Arena.ofConfined()) {
            var initialized = (int) CoInitializeEx.invokeExact(NULL, 0);
            var to = a.allocate(ADDRESS);
            check((int) CoCreateInstance.invokeExact(guid(a, "bcde0395-e52f-467c-8e3d-c4579291692e"), NULL, CLSCTX_ALL,
                guid(a, "a95664d2-9614-4f35-a746-de8db63617e6"), to));
            var enumerator = to.get(ADDRESS, 0);
            check((int) ENDPOINTS.invokeExact(slot(enumerator, 3), enumerator, ALL_FLOWS, ACTIVE_DEVICE, to));
            var devices = to.get(ADDRESS, 0);
            var manager2 = guid(a, "77aa99a0-1bd6-484f-8bc7-2c654c9a9b6f");
            for (var d = 0; d < number(a, devices, 3); d++) {
                var device = at(a, devices, 4, d);
                check((int) ACTIVATE.invokeExact(slot(device, 3), device, manager2, CLSCTX_ALL, NULL, to));
                var sessions = out(a, to.get(ADDRESS, 0), 5);
                for (var s = 0; s < number(a, sessions, 3); s++)
                    if (number(a, at(a, sessions, 4, s), 3) == SESSION_ACTIVE) return true;
            }
            return false;
        } catch (Throwable t) {
            t.printStackTrace();
            return true;
        }
    }
}
