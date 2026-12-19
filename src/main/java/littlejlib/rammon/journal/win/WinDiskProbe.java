package littlejlib.rammon.journal.win;

import littlejlib.rammon.journal.*;

import java.util.*;

import static java.lang.foreign.ValueLayout.*;

/** Disk activity per volume (performance counters) and per app (process I/O counts), without elevation. */
public final class WinDiskProbe {

    static final int READ_BYTES = 232, WRITE_BYTES = 240;

    final SystemQuery query = new SystemQuery(WinProcessProbe.PROCESS_INFORMATION);
    final WinProcessProbe processes = new WinProcessProbe();

    /** `usedAtBoot` maps a volume root to its used bytes at the first journal sample of this boot; a missing root is unknown. */
    public DiskUse read(long millis, Map<String, Long> usedAtBoot) {
        var before = io();
        var counters = WinPdh.read(millis, "\\LogicalDisk(*)\\Disk Read Bytes/sec", "\\LogicalDisk(*)\\Disk Write Bytes/sec",
            "\\LogicalDisk(*)\\Current Disk Queue Length");
        var after = io();
        var volumes = WinSensorProbe.volumes().stream().map(v -> new VolumeIo(v.root(), v.free(), v.total(), counters.get(0).getOrDefault(v.root(), 0.0),
            counters.get(1).getOrDefault(v.root(), 0.0), counters.get(2).getOrDefault(v.root(), 0.0), usedAtBoot.containsKey(v.root()) ? v.total() - v.free() - usedAtBoot.get(v.root()) : null)).toList();
        return new DiskUse(volumes, DiskUse.apps(processes.snapshot(), before, after, millis / 1000.0));
    }

    /** {read, written} bytes of every process so far. */
    public Map<Long, long[]> io() {
        return query.read(buffer -> {
            var map = new HashMap<Long, long[]>(512);
            var offset = 0L;
            while (true) {
                var entry = buffer.asSlice(offset);
                map.put(entry.get(JAVA_LONG, WinProcessProbe.PID), new long[] {entry.get(JAVA_LONG, READ_BYTES), entry.get(JAVA_LONG, WRITE_BYTES)});
                var next = entry.get(JAVA_INT, 0);
                if (next == 0) return map;
                offset += next;
            }
        });
    }
}
