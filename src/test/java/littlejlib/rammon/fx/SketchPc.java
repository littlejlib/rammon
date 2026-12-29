package littlejlib.rammon.fx;

import littlejlib.rammon.*;
import littlejlib.rammon.disk.*;
import littlejlib.rammon.journal.*;
import littlejlib.rammon.pc.*;
import littlejlib.rammon.picture.*;

import java.io.IOException;
import java.nio.file.*;
import java.time.Instant;
import java.util.*;

/// The invented PC of the design sketch, so that the real window can be laid beside the drawing it was made from.
public final class SketchPc implements PcSource {

    static final double GB = 1L << 30, MB = 1L << 20;
    /// name, processes, cpu, kernel, 1 min, RAM, committed, AMD load, AMD GB, NVIDIA load, NVIDIA GB, borrowed, read, write
    static final Object[][] APPS = {
        {"browser", 24, 20.9, 2.1, 19.8, 3.10, 4.61, 4.1, .09, 2.2, .31, .22, 1.1, .6}, {"java-build", 6, 17.8, 1.9, 12.2, 1.80, 2.40, 0, 0, 0, 0, 0, 3.2, 2.1},
        {"model-server", 3, 8.6, .4, 9.1, 1.21, 3.75, 0, 0, 61.0, 4.02, .35, .4, 0}, {"terminal", 12, 4.9, 1.2, 4.4, .70, .98, 2.6, .06, 0, 0, .04, .1, .2},
        {"editor", 5, 3.2, .3, 2.8, .60, .90, .9, .04, 0, 0, .05, 0, .1}, {"antivirus", 2, 2.4, 1.1, 1.7, .20, .44, 0, 0, 0, 0, 0, 1.3, 0},
        {"chat", 7, 1.6, .2, 1.9, .44, .71, 0, .03, 0, 0, .06, 0, 0}, {"window manager", 1, 1.1, .6, 1.2, .12, .31, 9.4, .19, 0, 0, .31, 0, 0},
        {"cloud-sync", 4, .5, .1, .6, .19, .33, 0, 0, 0, 0, 0, .3, .5}, {"photo-tool", 2, 0, 0, .3, .20, .55, 0, 0, .8, .14, .02, 0, 0},
        {"mail", 3, 0, 0, .1, .15, .26, 0, 0, 0, 0, .02, 0, 0}, {"music", 1, 0, 0, .2, .07, .12, 0, 0, 0, 0, 0, 0, 0}, {"radio", 1, 0, 0, 0, .04, .07, 0, 0, 0, 0, 0, 0, 0},
        {"notes", 1, 0, 0, 0, .03, .06, 0, 0, 0, 0, 0, 0, 0}, {"updater", 1, 0, 0, 0, .02, .04, 0, 0, 0, 0, 0, 0, 0}, {"printer", 1, 0, 0, 0, .01, .03, 0, 0, 0, 0, 0, 0, 0},
        {"calculator", 1, 0, 0, 0, .01, .02, 0, 0, 0, 0, 0, 0, 0}, {"clipboard", 1, 0, 0, 0, .01, .02, 0, 0, 0, 0, 0, 0, 0}};
    static final Object[][] DISK = {{"Users", 4.1, "Videos", 71, "Documents", 38, "Downloads", 34, "AppData", 29, "Pictures", 16}, {"code", 2.6, "projects", 41, "archive", 22, "tools", 11},
        {"Program Files", .3, "Games", 28, "Office", 14, "Java", 9, "Other", 11}, {"Windows", .9, "WinSxS", 16, "System32", 12, "Installer", 10},
        {"ProgramData", 1.2, "Packages", 18, "Cache", 11}, {"page file", 0.0, "page file", 16}};

    final String set;
    final Folders folders;

    /// `set` is normal, trouble (RAM and heat too high) or quiet (nothing on the NVIDIA card).
    SketchPc(String set, Path dir) throws IOException {
        this.set = set;
        if (new Scans(dir).all().isEmpty()) for (var last : List.of(false, true)) scan(dir.resolve("c--2026121" + (last ? 8 : 1) + "-120000.rmdk"), last);
        folders = new Folders(dir, Path.of("C:\\"));
        folders.open();
    }

    static void scan(Path file, boolean last) throws IOException {
        Files.createDirectories(file.getParent());
        var t = new TreeBuilder();
        var root = t.add(-1, "C:\\", 0, 0, 0, TreeBuilder.DIR);
        for (var d : DISK) {
            var flags = d[0].equals("Windows") || d[0].equals("page file") ? TreeBuilder.WINDOWS_OWNED : 0;
            var dir = t.add(root, (String) d[0], 0, 0, 0, TreeBuilder.DIR | flags);
            for (var i = 2; i < d.length; i += 2) {
                var size = (long) ((((Number) d[i + 1]).doubleValue() - (i == 2 && !last ? (double) d[1] : 0)) * GB);
                var inner = t.add(dir, (String) d[i], 0, 0, 0, TreeBuilder.DIR | flags);
                for (var k = 0; k < 4; k++) t.add(inner, "part " + k, size / 4, size / 4, 0, flags);
            }
        }
        DiskStore.write(t, new DiskStore.Info(System.currentTimeMillis() - 3 * 3_600_000L, 60_000, (long) (476 * GB), (long) (57 * GB), 1_400_000, 90_000, 14), file);
    }

    double figure(Object[] app, int at) {
        var v = ((Number) app[at]).doubleValue();
        if (set.equals("trouble")) v = app[0].equals("browser") && at == 5 ? 4.48 : app[0].equals("java-build") && at == 2 ? 52.8 : v;
        return set.equals("quiet") && app[0].equals("model-server") && (at == 9 || at == 10) ? 0 : v;
    }

    @Override public Pc read() {
        var amd = new GpuAdapter("A", "Built-in", GpuAdapter.AMD, (long) (GB / 2), sensors(set.equals("trouble") ? 89 : 82, .5, .43));
        var nvidia = new GpuAdapter("N", "Card", GpuAdapter.NVIDIA, (long) (6 * GB), sensors(64, 6, set.equals("quiet") ? .66 : 4.68));
        var processes = new ArrayList<ProcessInfo>();
        var values = new HashMap<Long, double[]>();
        var apps = new ArrayList<Node>();
        for (var a = 0; a < APPS.length; a++) {
            var app = APPS[a];
            var n = (int) app[1];
            var all = 0.0;
            for (var i = 0; i < n; i++) all += 1 / Math.pow(i + 1, 1.15);
            var parts = new ArrayList<Node>();
            for (var i = 0; i < n; i++) {
                var part = 1 / Math.pow(i + 1, 1.15) / all;
                var pid = 2140L + a * 612 + i * 148;
                var v = new double[14];
                for (var k = 0; k < 5; k++) v[k] = figure(app, k + 2) * part * (k < 3 ? 1 : GB);
                for (var k = 5; k < 10; k++) v[k] = figure(app, k + 2) * part * (k == 5 || k == 7 ? 1 : GB);
                v[11] = figure(app, 12) * part * MB;
                v[12] = figure(app, 13) * part * MB;
                v[10] = v[11] + v[12];
                values.put(pid, Arrays.copyOf(v, 15));
                processes.add(new ProcessInfo(pid, 1, (String) app[0], (long) v[4], (long) (v[3] * 1.18), (long) v[3], 0, Instant.now().minusSeconds(2_800 + 1_140L * a)));
                parts.add(Node.leaf(app[0] + " " + pid, (long) v[3], Kind.APPS, ""));
            }
            apps.add(n == 1 ? Node.leaf((String) app[0], parts.getFirst().bytes(), Kind.APPS, "") : Node.group((String) app[0], Kind.APPS, "", parts));
        }
        processes.add(new ProcessInfo(4, 0, Breakdown.COMPRESSION, 0, (long) (.33 * GB), (long) (.33 * GB), 0, Instant.EPOCH));
        var bad = set.equals("trouble");
        var tree = Node.group("Installed RAM", Kind.ALL, "", List.of(Node.group("Apps", Kind.APPS, "", apps), leaf("Windows and drivers", 3.10, Kind.WINDOWS),
            leaf("Shared and unaccounted", .94, Kind.SHARED), leaf("Cache, reusable at once", bad ? .74 : 1.60, Kind.CACHE), leaf("Free", bad ? .34 : .86, Kind.FREE)));
        var heat = new Thermal(bad ? 91 : 84, -1, 100, 47, -1, 2900, false, false);
        var sensors = new Sensors(bad ? 970 : 620, 640, 64, 2900, 3200, List.of(), List.of(new Volume("C:", (long) (57 * GB), (long) (476 * GB))), heat);
        var graphics = new GpuUse(List.of(amd, nvidia), Map.of("A", 17.0, "N", set.equals("quiet") ? 3.0 : 64.0), List.of());
        return Pc.of(new Reading(Instant.now(), new MemoryStats((long) (15.4 * GB), (long) ((bad ? 1.08 : 2.46) * GB), (long) (31.6 * GB), (long) (36.1 * GB), 0, 0),
            new Swap((long) (22 * GB), (long) (9.1 * GB)), new Vitals(sensors, graphics, 12), 16, processes, Figures.columns(List.of(amd, nvidia)), values, Map.of(), tree,
            folders.parts(List.of()), folders.scanned()));
    }

    static Node leaf(String name, double gb, Kind kind) { return Node.leaf(name, (long) (gb * GB), kind, ""); }

    static GpuSensors sensors(int celsius, double total, double used) { return new GpuSensors(celsius, -1, -1, -1, -1, 0, (long) (total * GB), (long) ((total - used) * GB)); }

    @Override public Folders folders() { return folders; }

    @Override public void close() { folders.close(); }
}
