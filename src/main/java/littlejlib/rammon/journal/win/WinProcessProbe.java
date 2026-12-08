package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.ProcessInfo;
import littlejlib.rammon.journal.ProcessProbe;

import java.lang.foreign.MemorySegment;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import static java.lang.foreign.ValueLayout.*;
import static java.nio.charset.StandardCharsets.UTF_16LE;

/** One call lists every process, protected ones included, without opening any. 64-bit layout. */
public final class WinProcessProbe implements ProcessProbe {

    static final int PROCESS_INFORMATION = 5;
    static final int PRIVATE_WS = 8, CREATED = 32, NAME_LENGTH = 56, NAME_BUFFER = 64, PID = 80, PARENT = 88, HANDLES = 96,
        WORKING_SET = 144, PRIVATE_BYTES = 200;
    static final long FILETIME_EPOCH_MILLIS = 11_644_473_600_000L;

    final SystemQuery query = new SystemQuery(PROCESS_INFORMATION);

    @Override public List<ProcessInfo> snapshot() { return query.read(WinProcessProbe::parse); }

    static List<ProcessInfo> parse(MemorySegment buffer) {
        var list = new ArrayList<ProcessInfo>(512);
        var offset = 0L;
        while (true) {
            var entry = buffer.asSlice(offset);
            list.add(new ProcessInfo(entry.get(JAVA_LONG, PID), entry.get(JAVA_LONG, PARENT), name(buffer, entry),
                entry.get(JAVA_LONG, PRIVATE_BYTES), entry.get(JAVA_LONG, WORKING_SET), entry.get(JAVA_LONG, PRIVATE_WS),
                entry.get(JAVA_INT, HANDLES), started(entry.get(JAVA_LONG, CREATED))));
            var next = entry.get(JAVA_INT, 0);
            if (next == 0) return list;
            offset += next;
        }
    }

    /** The name pointer is absolute and points back into the same buffer. */
    static String name(MemorySegment buffer, MemorySegment entry) {
        var length = Short.toUnsignedInt(entry.get(JAVA_SHORT, NAME_LENGTH));
        if (length == 0) return entry.get(JAVA_LONG, PID) == 0 ? "Idle" : "";
        var at = entry.get(ADDRESS, NAME_BUFFER).address() - buffer.address();
        return new String(buffer.asSlice(at, length).toArray(JAVA_BYTE), UTF_16LE);
    }

    static Instant started(long filetime) {
        return filetime == 0 ? Instant.EPOCH : Instant.ofEpochMilli(filetime / 10_000 - FILETIME_EPOCH_MILLIS);
    }
}
