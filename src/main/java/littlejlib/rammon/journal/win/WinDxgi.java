package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.GpuAdapter;
import littlejlib.rammon.journal.GpuSensors;

import java.lang.foreign.*;
import java.lang.invoke.MethodHandle;
import java.util.*;

import static java.lang.foreign.ValueLayout.*;
import static java.nio.charset.StandardCharsets.UTF_16LE;

/** The installed graphics adapters with their LUIDs, so a counter instance can be named. COM vtable calls through FFM. */
final class WinDxgi {

    static final MethodHandle CREATE = Native.fn("dxgi", "CreateDXGIFactory1", JAVA_INT, ADDRESS, ADDRESS).orElseThrow();
    static final int RELEASE = 2, ENUM_ADAPTERS1 = 12, GET_DESC1 = 10;
    static final int DESC_BYTES = 312, VENDOR = 256, DEDICATED = 272, LUID_LOW = 296, LUID_HIGH = 300, FLAGS = 304, SOFTWARE = 2, MICROSOFT = 0x1414;

    static List<GpuAdapter> adapters() {
        try (var arena = Arena.ofConfined()) {
            var iid = arena.allocate(16, 4);
            iid.set(JAVA_INT, 0, 0x770aae78);
            iid.set(JAVA_SHORT, 4, (short) 0xf26f);
            iid.set(JAVA_SHORT, 6, (short) 0x4dba);
            iid.set(JAVA_BYTE, 8, (byte) 0xa8);
            iid.set(JAVA_BYTE, 9, (byte) 0x29);
            iid.set(JAVA_BYTE, 10, (byte) 0x25);
            iid.set(JAVA_BYTE, 11, (byte) 0x3c);
            iid.set(JAVA_BYTE, 12, (byte) 0x83);
            iid.set(JAVA_BYTE, 13, (byte) 0xd1);
            iid.set(JAVA_BYTE, 14, (byte) 0xb3);
            iid.set(JAVA_BYTE, 15, (byte) 0x87);
            var out = arena.allocate(ADDRESS);
            if ((int) CREATE.invokeExact(iid, out) != 0) return List.of();
            var factory = out.get(ADDRESS, 0);
            var list = new ArrayList<GpuAdapter>();
            for (var i = 0; ; i++) {
                var adapter = arena.allocate(ADDRESS);
                if ((int) call(factory, ENUM_ADAPTERS1, FunctionDescriptor.of(JAVA_INT, ADDRESS, JAVA_INT, ADDRESS), i, adapter) != 0) break;
                var a = adapter.get(ADDRESS, 0);
                var desc = arena.allocate(DESC_BYTES, 8);
                call(a, GET_DESC1, FunctionDescriptor.of(JAVA_INT, ADDRESS, ADDRESS), desc);
                // Microsoft's own adapters draw on the processor: they are no graphics cards, even where they do not say so.
                if ((desc.get(JAVA_INT, FLAGS) & SOFTWARE) == 0 && desc.get(JAVA_INT, VENDOR) != MICROSOFT) list.add(new GpuAdapter(
                    String.format("0x%08X_0x%08X", desc.get(JAVA_INT, LUID_HIGH), desc.get(JAVA_INT, LUID_LOW)), name(desc),
                    desc.get(JAVA_INT, VENDOR), desc.get(JAVA_LONG, DEDICATED), GpuSensors.UNKNOWN));
                call(a, RELEASE, FunctionDescriptor.of(JAVA_INT, ADDRESS));
            }
            call(factory, RELEASE, FunctionDescriptor.of(JAVA_INT, ADDRESS));
            return list;
        } catch (Throwable t) { throw Native.fail(t); }
    }

    static String name(MemorySegment desc) {
        var chars = 0;
        while (chars < 128 && desc.get(JAVA_SHORT, chars * 2L) != 0) chars++;
        return new String(desc.asSlice(0, chars * 2L).toArray(JAVA_BYTE), UTF_16LE);
    }

    /** Calls slot `index` of a COM object's vtable; `self` is passed first. */
    static Object call(MemorySegment self, int index, FunctionDescriptor type, Object... args) throws Throwable {
        var vtable = self.reinterpret(8).get(ADDRESS, 0).reinterpret(8L * (index + 1));
        var all = new Object[args.length + 1];
        all[0] = self;
        System.arraycopy(args, 0, all, 1, args.length);
        return Linker.nativeLinker().downcallHandle(vtable.get(ADDRESS, 8L * index), type).invokeWithArguments(all);
    }
}
