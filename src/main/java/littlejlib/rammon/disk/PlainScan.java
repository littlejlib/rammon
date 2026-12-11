package littlejlib.rammon.disk;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.RecursiveTask;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.LongConsumer;

/// The scan that needs no elevation: walks the folders, the top levels in parallel. Junctions and symbolic links are
/// recorded and never followed. The allocated size is the logical size rounded up to a 4 KiB cluster until a native call gives the real one.
public final class PlainScan {

    static final long CLUSTER = 4096;
    static final int SPLIT_DEPTH = 5, THREADS = 64;
    static final Set<String> OWNED_FILES = Set.of("pagefile.sys", "hiberfil.sys", "swapfile.sys");

    public record Result(TreeBuilder tree, DiskStore.Info info) {}

    public static Result run(Path root, LongConsumer progress) throws IOException {
        var started = System.currentTimeMillis();
        var seen = new AtomicLong();
        var rootText = root.toAbsolutePath().normalize().toString();
        var pool = new ForkJoinPool(THREADS);
        TreeBuilder t;
        try {
            var attrs = Files.readAttributes(root, BasicFileAttributes.class);
            t = pool.invoke(new Job(root, rootText, 0, attrs.lastModifiedTime().toMillis(), 0, seen, progress));
        } finally { pool.shutdown(); }
        long files = 0, dirs = 0, bad = 0;
        for (var i = 0; i < t.n; i++) {
            if ((t.flags[i] & TreeBuilder.DIR) != 0) dirs++; else files++;
            if ((t.flags[i] & TreeBuilder.UNREADABLE) != 0) bad++;
        }
        long total = 0, free = 0;
        try {
            var store = Files.getFileStore(root);
            total = store.getTotalSpace();
            free = store.getUsableSpace();
        } catch (IOException ignored) {}
        return new Result(t, new DiskStore.Info(started, System.currentTimeMillis() - started, total, free, files, dirs, bad));
    }

    /// One folder and everything below it, as its own small tree whose entry 0 is the folder.
    static final class Job extends RecursiveTask<TreeBuilder> {
        final Path dir;
        final String name;
        final int depth;
        final long mtime, flags;
        final AtomicLong seen;
        final LongConsumer progress;

        Job(Path dir, String name, int depth, long mtime, long flags, AtomicLong seen, LongConsumer progress) {
            this.dir = dir; this.name = name; this.depth = depth; this.mtime = mtime; this.flags = flags; this.seen = seen; this.progress = progress;
        }

        @Override protected TreeBuilder compute() {
            var t = new TreeBuilder();
            var root = t.add(-1, name, 0, 0, mtime, TreeBuilder.DIR | (int) flags);
            var jobs = new ArrayList<Job>();
            fill(t, root, dir, depth, jobs, depth < SPLIT_DEPTH);
            jobs.forEach(Job::fork);
            for (var j : jobs) t.adopt(j.join(), j.parentIndex);
            return t;
        }

        int parentIndex;

        void fill(TreeBuilder t, int at, Path d, int level, List<Job> jobs, boolean split) {
            var subdirs = new ArrayList<Object[]>();
            try {
                Files.walkFileTree(d, EnumSet.noneOf(FileVisitOption.class), 1, new SimpleFileVisitor<Path>() {
                    @Override public FileVisitResult preVisitDirectory(Path p, BasicFileAttributes a) { return FileVisitResult.CONTINUE; }

                    @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                        var n = f.getFileName().toString();
                        if (a.isDirectory() && !a.isSymbolicLink() && !a.isOther()) {
                            subdirs.add(new Object[]{f, n, a.lastModifiedTime().toMillis()});
                            return FileVisitResult.CONTINUE;
                        }
                        var link = a.isOther() || a.isSymbolicLink();
                        if (a.isDirectory()) {
                            t.add(at, n, 0, 0, a.lastModifiedTime().toMillis(), TreeBuilder.DIR | TreeBuilder.REPARSE | owned(n, true, level));
                        } else {
                            var size = a.isSymbolicLink() ? 0 : a.size();
                            t.add(at, n, size, (size + CLUSTER - 1) / CLUSTER * CLUSTER, a.lastModifiedTime().toMillis(),
                                (link ? TreeBuilder.REPARSE : 0) | owned(n, false, level));
                        }
                        if (seen.incrementAndGet() % 100_000 == 0 && progress != null) progress.accept(seen.get());
                        return FileVisitResult.CONTINUE;
                    }

                    @Override public FileVisitResult visitFileFailed(Path f, IOException e) {
                        if (f.equals(d)) { t.flags[at] |= TreeBuilder.UNREADABLE; return FileVisitResult.CONTINUE; }
                        var n = f.getFileName() == null ? f.toString() : f.getFileName().toString();
                        var isDir = Files.isDirectory(f, LinkOption.NOFOLLOW_LINKS);
                        t.add(at, n, 0, 0, 0, TreeBuilder.UNREADABLE | (isDir ? TreeBuilder.DIR : 0) | owned(n, isDir, level));
                        return FileVisitResult.CONTINUE;
                    }
                });
            } catch (IOException e) {
                t.flags[at] |= TreeBuilder.UNREADABLE;
            }
            for (var s : subdirs) {
                var p = (Path) s[0];
                var n = (String) s[1];
                var f = owned(n, true, level);
                if (split) {
                    var j = new Job(p, n, level + 1, (long) s[2], f, seen, progress);
                    j.parentIndex = at;
                    jobs.add(j);
                } else {
                    var child = t.add(at, n, 0, 0, (long) s[2], TreeBuilder.DIR | f);
                    fill(t, child, p, level + 1, jobs, false);
                }
            }
        }
    }

    /// Windows-owned items: the page, hibernation and swap files and the two protected folders. Level 0 is the volume's top.
    static int owned(String name, boolean dir, int level) {
        var n = name.toLowerCase(Locale.ROOT);
        if (!dir) return level == 0 && OWNED_FILES.contains(n) ? TreeBuilder.WINDOWS_OWNED : 0;
        return n.equals("winsxs") || (level == 0 && n.equals("system volume information")) ? TreeBuilder.WINDOWS_OWNED : 0;
    }
}
