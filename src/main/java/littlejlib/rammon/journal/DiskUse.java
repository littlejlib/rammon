package littlejlib.rammon.journal;

import littlejlib.rammon.picture.AppGroups;

import java.util.*;

/// Disk activity between two readings: each volume, and each app with all its processes summed.
public record DiskUse(List<VolumeIo> volumes, List<AppIo> apps) {

    /** `before` and `after` map a pid to {read bytes, write bytes} transferred so far; `seconds` separates them. */
    public static List<AppIo> apps(List<ProcessInfo> processes, Map<Long, long[]> before, Map<Long, long[]> after, double seconds) {
        return AppGroups.of(processes).entrySet().stream().map(e -> {
            var read = 0L;
            var write = 0L;
            for (var p : e.getValue()) {
                var a = after.get(p.pid());
                var b = before.getOrDefault(p.pid(), new long[2]);
                if (a == null) continue;
                read += Math.max(0, a[0] - b[0]);
                write += Math.max(0, a[1] - b[1]);
            }
            return new AppIo(e.getKey(), e.getValue().size(), read / seconds, write / seconds);
        }).filter(a -> a.readBps() + a.writeBps() > 0)
            .sorted(Comparator.comparingDouble((AppIo a) -> a.readBps() + a.writeBps()).reversed()).toList();
    }
}
