package littlejlib.rammon.disk;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayDeque;
import java.util.Locale;
import java.util.Set;
import java.util.function.LongConsumer;

/// The scan that needs no elevation: walks the folders. Junctions and symbolic links are recorded and never followed.
/// The allocated size is the logical size rounded up to a 4 KiB cluster until a native call gives the real one.
public final class PlainScan {

    static final long CLUSTER = 4096;
    static final Set<String> OWNED_FILES = Set.of("pagefile.sys", "hiberfil.sys", "swapfile.sys");

    public record Result(TreeBuilder tree, DiskStore.Info info) {}

    public static Result run(Path root, LongConsumer progress) throws IOException {
        var started = System.currentTimeMillis();
        var t = new TreeBuilder();
        var stack = new ArrayDeque<Integer>();
        var counts = new long[3];
        var rootText = root.toAbsolutePath().normalize().toString();
        var visitor = new SimpleFileVisitor<Path>() {
            @Override public FileVisitResult preVisitDirectory(Path dir, BasicFileAttributes a) {
                var first = stack.isEmpty();
                var name = first ? rootText : dir.getFileName().toString();
                var flags = TreeBuilder.DIR | owned(name, true, stack.size());
                if (!first && (a.isSymbolicLink() || a.isOther())) {
                    t.add(stack.peek(), name, 0, 0, a.lastModifiedTime().toMillis(), flags | TreeBuilder.REPARSE);
                    return FileVisitResult.SKIP_SUBTREE;
                }
                stack.push(t.add(first ? -1 : stack.peek(), name, 0, 0, a.lastModifiedTime().toMillis(), flags));
                counts[1]++;
                return FileVisitResult.CONTINUE;
            }

            @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                var flags = owned(f.getFileName().toString(), false, stack.size()) | (a.isOther() || a.isSymbolicLink() ? TreeBuilder.REPARSE : 0);
                var size = a.isSymbolicLink() ? 0 : a.size();
                t.add(stack.peek(), f.getFileName().toString(), size, (size + CLUSTER - 1) / CLUSTER * CLUSTER, a.lastModifiedTime().toMillis(), flags);
                if (++counts[0] % 100_000 == 0 && progress != null) progress.accept(counts[0]);
                return FileVisitResult.CONTINUE;
            }

            @Override public FileVisitResult visitFileFailed(Path f, IOException e) {
                counts[2]++;
                if (stack.isEmpty()) return FileVisitResult.TERMINATE;
                var dir = Files.isDirectory(f, LinkOption.NOFOLLOW_LINKS);
                t.add(stack.peek(), f.getFileName().toString(), 0, 0, 0, TreeBuilder.UNREADABLE | (dir ? TreeBuilder.DIR : 0) | owned(f.getFileName().toString(), dir, stack.size()));
                return FileVisitResult.CONTINUE;
            }

            @Override public FileVisitResult postVisitDirectory(Path dir, IOException e) {
                if (e != null) counts[2]++;
                stack.pop();
                return FileVisitResult.CONTINUE;
            }
        };
        Files.walkFileTree(root, visitor);
        long total = 0, free = 0;
        try {
            var store = Files.getFileStore(root);
            total = store.getTotalSpace();
            free = store.getUsableSpace();
        } catch (IOException ignored) {}
        return new Result(t, new DiskStore.Info(started, System.currentTimeMillis() - started, total, free, counts[0], counts[1], counts[2]));
    }

    /// Windows-owned items: the page, hibernation and swap files and the two protected folders. Depth 1 is the volume's top.
    static int owned(String name, boolean dir, int depth) {
        var n = name.toLowerCase(Locale.ROOT);
        if (!dir) return depth == 1 && OWNED_FILES.contains(n) ? TreeBuilder.WINDOWS_OWNED : 0;
        return n.equals("winsxs") || (depth == 1 && n.equals("system volume information")) ? TreeBuilder.WINDOWS_OWNED : 0;
    }
}
