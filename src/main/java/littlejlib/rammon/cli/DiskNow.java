package littlejlib.rammon.cli;

import littlejlib.rammon.journal.*;

import java.util.stream.Collectors;

import static littlejlib.rammon.cli.Json.map;

/// `rammon disk now`: capacity and activity. What fills the volume is `rammon disk map`.
public final class DiskNow {

    public static String run(DiskUse use, int limit, boolean json) {
        var apps = use.apps().stream().limit(limit).toList();
        if (json) return Json.of(map("volumes", use.volumes().stream().map(v -> map("root", v.root(), "freeBytes", v.free(), "totalBytes", v.total(),
            "readBytesPerSecond", Math.round(v.readBps()), "writeBytesPerSecond", Math.round(v.writeBps()), "queue", Cpu.round(v.queue()),
            "grownSinceBootBytes", v.grownSinceBoot())).toList(), "apps", apps.stream().map(a -> map("app", a.name(), "processes", a.processes(),
            "readBytesPerSecond", Math.round(a.readBps()), "writeBytesPerSecond", Math.round(a.writeBps()))).toList()));
        return use.volumes().stream().map(v -> String.format("%-4s %6s free of %6s  read %9s  write %9s  queue %4.1f%s", v.root(), gb(v.free()), gb(v.total()),
                rate(v.readBps()), rate(v.writeBps()), v.queue(), v.grownSinceBoot() == null ? "" : "  since boot " + (v.grownSinceBoot() >= 0 ? "+" : "-") + gb(Math.abs(v.grownSinceBoot()))))
            .collect(Collectors.joining("\n")) + String.format("%n%-28s %10s %10s %5s%n", "APP", "READ", "WRITE", "PROCS")
            + apps.stream().map(a -> String.format("%-28s %10s %10s %5d", a.name(), rate(a.readBps()), rate(a.writeBps()), a.processes()))
                .collect(Collectors.joining("\n")) + "\n(per app: all file, pipe and network transfers it issued)";
    }

    static String gb(long bytes) { return String.format("%.1f GB", bytes / 1073741824.0); }

    static String rate(double bps) { return bps >= 1048576 ? String.format("%.1f MB/s", bps / 1048576) : String.format("%.0f KB/s", bps / 1024); }
}
