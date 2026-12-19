package littlejlib.rammon.pc;

import littlejlib.rammon.disk.*;
import littlejlib.rammon.picture.*;

import java.io.IOException;
import java.nio.file.Path;
import java.time.Instant;
import java.util.*;
import java.util.function.LongConsumer;

/// What fills a volume, from its newest saved scan, with the scan before it for the growth. Safe to ask from two threads.
public final class Folders implements AutoCloseable {

    static final int SHOWN = 30, DEPTH = 2;

    final Scans scans;
    final Path volume;
    DiskStore now, before;
    int[] files;

    public Folders(Path dir, Path volume) {
        scans = new Scans(dir);
        this.volume = volume;
    }

    /// Opens the newest scan, or leaves everything empty when the volume was never scanned.
    public synchronized void open() throws IOException {
        close();
        var saved = scans.covering(volume);
        if (saved.isEmpty()) return;
        var all = scans.of(saved.get().key());
        now = DiskStore.open(all.getFirst().file());
        if (all.size() > 1) before = DiskStore.open(all.get(1).file());
    }

    /// Takes minutes. The old scan stays readable meanwhile.
    public void scan(LongConsumer progress) throws IOException {
        scans.scan(volume, progress);
        open();
    }

    public synchronized boolean known() { return now != null; }

    public synchronized Instant scanned() { return now == null ? null : Instant.ofEpochMilli(now.info().startedMillis()); }

    public synchronized DiskStore.Info info() { return now == null ? null : now.info(); }

    /// The biggest folders with their biggest parts; along `path` as deep as it goes, so that one can go on from its end.
    public synchronized List<Node> parts(List<String> path) { return now == null ? List.of() : node(0, DEPTH, path).children(); }

    Node node(int i, int depth, List<String> path) {
        var kids = new ArrayList<Node>();
        var first = now.firstChild(i);
        if (now.isDir(i) && depth > 0 && first >= 0) {
            var shown = 0L;
            for (var c = first; c < first + Math.min(now.childCount(i), SHOWN); c++) {
                var along = !path.isEmpty() && now.name(c).equals(path.getFirst());
                var k = node(c, along ? DEPTH + 1 : depth - 1, along ? path.subList(1, path.size()) : List.of());
                if (k.bytes() <= 0) continue;
                kids.add(k);
                shown += k.bytes();
            }
            var rest = now.allocated(i) - shown;
            if (rest > 0 && !kids.isEmpty()) kids.add(Node.leaf("(" + Math.max(1, now.childCount(i) - kids.size()) + " smaller)", rest, Kind.RESERVED, ""));
        }
        var flags = now.flags(i);
        var kind = (flags & TreeBuilder.WINDOWS_OWNED) != 0 || i > 0 && now.parent(i) == 0 && now.name(i).equalsIgnoreCase("Windows") ? Kind.WINDOWS : (flags & (TreeBuilder.REPARSE | TreeBuilder.UNREADABLE)) != 0 ? Kind.RESERVED : Kind.APPS;
        return new Node(i == 0 ? now.path(0) : now.name(i), now.allocated(i), kind, "", kids);
    }

    public synchronized String path(List<String> steps) {
        var root = volume.toString();
        return steps.isEmpty() ? root : (root.endsWith("\\") ? root : root + "\\") + String.join("\\", steps);
    }

    /// Files in a folder at any depth, or -1.
    public synchronized int files(List<String> steps) {
        var at = now == null ? -1 : now.find(path(steps));
        if (at < 0) return -1;
        if (files == null) count();
        return now.isDir(at) ? files[at] : 1;
    }

    /// The entries are stored parents first, so one pass from the end adds everything up.
    void count() {
        files = new int[now.count()];
        for (var i = files.length - 1; i > 0; i--) files[now.parent(i)] += now.isDir(i) ? files[i] : 1;
    }

    /// Bytes gained since the scan before, or null when there is none or it did not have the folder.
    public synchronized Long grown(List<String> steps) {
        if (now == null || before == null) return null;
        var a = now.find(path(steps));
        var b = before.find(path(steps));
        return a < 0 || b < 0 ? null : (Long) (now.allocated(a) - before.allocated(b));
    }

    @Override public synchronized void close() {
        if (now != null) now.close();
        if (before != null) before.close();
        now = before = null;
        files = null;
    }
}
