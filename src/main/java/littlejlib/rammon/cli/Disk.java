package littlejlib.rammon.cli;

import littlejlib.rammon.disk.DiskStore;
import littlejlib.rammon.disk.Scans;
import littlejlib.rammon.disk.TreeBuilder;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import static littlejlib.rammon.cli.Json.map;

/// `rammon disk map <path>`: the biggest entries under a path from a saved scan, with the growth since the scan before it.
public final class Disk {

    public static String size(long b) {
        var a = Math.abs(b);
        if (a >= 1L << 30) return String.format(Locale.ROOT, "%.1f GB", b / (double) (1L << 30));
        if (a >= 1L << 20) return String.format(Locale.ROOT, "%.1f MB", b / (double) (1L << 20));
        if (a >= 1L << 10) return String.format(Locale.ROOT, "%.0f KB", b / 1024.0);
        return b + " B";
    }

    /// One shown entry and what is shown below it.
    record Row(String name, boolean dir, int flags, long size, long allocated, long delta, boolean hasDelta, double percent, long files, List<Row> below) {}

    public static String show(Path scanFile, Path previousFile, String path, int top, int depth, boolean json) throws IOException {
        try (var now = DiskStore.open(scanFile); var before = previousFile == null ? null : DiskStore.open(previousFile)) {
            var at = now.find(path);
            if (at < 0) return "Not in the scan " + now.name(0) + ": " + path;
            var prevAt = before == null ? -1 : before.find(now.path(at));
            var rows = rows(now, before, at, prevAt, top, depth);
            var info = now.info();
            var head = new Head(now.path(at), now.size(at), now.allocated(at), now.name(0), info, before == null ? null : before.info());
            return json ? Json.of(map("path", head.path, "scan", head.root, "scannedAtMs", info.startedMillis(), "scanSeconds", info.durationMillis() / 1000.0,
                "sizeBytes", head.size, "allocatedBytes", head.allocated, "volumeTotalBytes", info.volumeTotal(), "volumeFreeBytes", info.volumeFree(),
                "unreadable", info.unreadable(), "previousScanAtMs", before == null ? null : before.info().startedMillis(), "entries", toJson(rows)))
                : text(head, rows, top);
        }
    }

    record Head(String path, long size, long allocated, String root, DiskStore.Info info, DiskStore.Info previous) {}

    static List<Row> rows(DiskStore now, DiskStore before, int at, int prevAt, int top, int depth) {
        var out = new ArrayList<Row>();
        var total = Math.max(1, now.allocated(at));
        var first = now.firstChild(at);
        for (var c = first; first >= 0 && c < first + now.childCount(at) && c < first + top; c++) {
            var name = now.name(c);
            var match = prevAt < 0 ? -1 : child(before, prevAt, name);
            var below = depth > 1 && now.isDir(c) ? rows(now, before, c, match, top, depth - 1) : List.<Row>of();
            out.add(new Row(name, now.isDir(c), now.flags(c), now.size(c), now.allocated(c), match < 0 ? 0 : now.allocated(c) - before.allocated(match),
                before != null && prevAt >= 0 && match >= 0, 100.0 * now.allocated(c) / total, now.childCount(c), below));
        }
        return out;
    }

    static int child(DiskStore s, int at, String name) {
        var first = s.firstChild(at);
        for (var c = first; first >= 0 && c < first + s.childCount(at); c++) if (s.name(c).equalsIgnoreCase(name)) return c;
        return -1;
    }

    static String text(Head h, List<Row> rows, int top) {
        var sb = new StringBuilder();
        var when = Instant.ofEpochMilli(h.info.startedMillis()).atZone(ZoneId.systemDefault()).toLocalDateTime().toString().replace('T', ' ');
        sb.append(String.format(Locale.ROOT, "%s  %s on disk (%s of file sizes)  scanned %s in %.0f s%s%n", h.path, size(h.allocated), size(h.size),
            when.substring(0, 16), h.info.durationMillis() / 1000.0, h.info.unreadable() > 0 ? ", " + h.info.unreadable() + " places not readable without elevation" : ""));
        if (h.info.volumeTotal() > 0 && h.path.equalsIgnoreCase(h.root))
            sb.append(String.format(Locale.ROOT, "volume %s, free %s%n", size(h.info.volumeTotal()), size(h.info.volumeFree())));
        sb.append(String.format("%10s %10s %6s %10s  %s%n", "ON DISK", "SIZE", "%", "SINCE LAST", "NAME"));
        lines(sb, rows, 0);
        return sb.toString().stripTrailing();
    }

    static void lines(StringBuilder sb, List<Row> rows, int indent) {
        for (var r : rows) {
            var mark = (r.flags & TreeBuilder.REPARSE) != 0 ? "  [link, not followed]" : (r.flags & TreeBuilder.WINDOWS_OWNED) != 0 ? "  [Windows]"
                : (r.flags & TreeBuilder.UNREADABLE) != 0 ? "  [not readable]" : "";
            sb.append(String.format(Locale.ROOT, "%10s %10s %5.1f%% %10s  %s%s%s%s%n", size(r.allocated), size(r.size), r.percent,
                r.hasDelta ? (r.delta == 0 ? "" : (r.delta > 0 ? "+" : "") + size(r.delta)) : "", "  ".repeat(indent), r.name, r.dir ? "\\" : "", mark));
            lines(sb, r.below, indent + 1);
        }
    }

    static List<Object> toJson(List<Row> rows) {
        return rows.stream().map(r -> (Object) map("name", r.name, "directory", r.dir, "allocatedBytes", r.allocated, "sizeBytes", r.size,
            "percentOfParent", Math.round(r.percent * 10) / 10.0, "growthBytes", r.hasDelta ? (Object) r.delta : null, "entries", r.files,
            "windowsOwned", (r.flags & TreeBuilder.WINDOWS_OWNED) != 0, "link", (r.flags & TreeBuilder.REPARSE) != 0,
            "unreadable", (r.flags & TreeBuilder.UNREADABLE) != 0, "below", toJson(r.below))).toList();
    }

    /// `rammon disk store`: what is kept and how big it is.
    public static String store(Scans scans) throws IOException {
        var all = scans.all();
        if (all.isEmpty()) return "No saved disk scans. Make one with: rammon disk scan C:\\";
        var sb = new StringBuilder();
        for (var s : all) sb.append(String.format(Locale.ROOT, "%10s  %s%n", size(s.bytes()), s.file().getFileName()));
        sb.append(String.format(Locale.ROOT, "%10s  total in %s (the newest %d scans of each root are kept)", size(scans.totalBytes()), all.getFirst().file().getParent(), Scans.KEEP));
        return sb.toString();
    }
}
