package littlejlib.rammon.disk;

import java.io.IOException;
import java.lang.foreign.Arena;
import java.lang.foreign.MemorySegment;
import java.lang.foreign.ValueLayout;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Locale;

/// One scan on disk, memory mapped. A 128-byte header, then 48-byte records in breadth-first order, then the name pool.
/// Record: parent i32, flags i32, size i64, allocated i64, modified-ms i64, name offset i32, name length i32, first child i32,
/// child count i32. The children of an entry are the range [firstChild, firstChild+childCount), biggest first.
public final class DiskStore implements AutoCloseable {

    static final int MAGIC = 0x4B444D52, VERSION = 1, HEADER = 128, REC = 48;
    static final ValueLayout.OfInt I = ValueLayout.JAVA_INT_UNALIGNED;
    static final ValueLayout.OfLong L = ValueLayout.JAVA_LONG_UNALIGNED;

    /// What the scan knew about itself, kept in the header.
    public record Info(long startedMillis, long durationMillis, long volumeTotal, long volumeFree, long files, long dirs, long unreadable) {}

    private final Arena arena;
    private final MemorySegment seg;
    private final int count;
    private final long poolAt;

    private DiskStore(Arena arena, MemorySegment seg) {
        this.arena = arena;
        this.seg = seg;
        if (seg.byteSize() < HEADER || seg.get(I, 0) != MAGIC || seg.get(I, 4) != VERSION) throw new IllegalArgumentException("not a rammon disk scan");
        count = seg.get(I, 8);
        poolAt = seg.get(L, 16);
    }

    public static DiskStore open(Path file) throws IOException {
        var arena = Arena.ofShared();
        try (var ch = FileChannel.open(file, StandardOpenOption.READ)) {
            return new DiskStore(arena, ch.map(FileChannel.MapMode.READ_ONLY, 0, ch.size(), arena));
        } catch (IOException | RuntimeException e) {
            arena.close();
            throw e;
        }
    }

    /// Sums, orders and writes a finished scan. Returns the number of entries.
    public static int write(TreeBuilder t, Info info, Path file) throws IOException {
        t.sum();
        var n = t.n;
        var first = new int[n];
        var kids = new int[n];
        var order = t.layout(first, kids);
        var at = new int[n];
        for (var i = 0; i < n; i++) at[order[i]] = i;
        var total = HEADER + (long) n * REC + t.poolLen;
        try (var arena = Arena.ofConfined(); var ch = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.READ,
            StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING)) {
            var s = ch.map(FileChannel.MapMode.READ_WRITE, 0, total, arena);
            s.set(I, 0, MAGIC);
            s.set(I, 4, VERSION);
            s.set(I, 8, n);
            s.set(L, 16, HEADER + (long) n * REC);
            s.set(L, 24, t.poolLen);
            s.set(L, 32, info.startedMillis);
            s.set(L, 40, info.durationMillis);
            s.set(L, 48, info.volumeTotal);
            s.set(L, 56, info.volumeFree);
            s.set(L, 64, info.files);
            s.set(L, 72, info.dirs);
            s.set(L, 80, info.unreadable);
            for (var pos = 0; pos < n; pos++) {
                var o = order[pos];
                var b = HEADER + (long) pos * REC;
                s.set(I, b, o == 0 ? -1 : at[t.parent[o]]);
                s.set(I, b + 4, t.flags[o]);
                s.set(L, b + 8, t.size[o]);
                s.set(L, b + 16, t.alloc[o]);
                s.set(L, b + 24, t.mtime[o]);
                s.set(I, b + 32, t.nameOff[o]);
                s.set(I, b + 36, t.nameLen[o]);
                s.set(I, b + 40, first[pos]);
                s.set(I, b + 44, kids[pos]);
            }
            MemorySegment.copy(t.pool, 0, s, ValueLayout.JAVA_BYTE, HEADER + (long) n * REC, t.poolLen);
            s.force();
        }
        return n;
    }

    public int count() { return count; }
    public Info info() {
        return new Info(seg.get(L, 32), seg.get(L, 40), seg.get(L, 48), seg.get(L, 56), seg.get(L, 64), seg.get(L, 72), seg.get(L, 80));
    }

    private long rec(int i) {
        if (i < 0 || i >= count) throw new IndexOutOfBoundsException(i);
        return HEADER + (long) i * REC;
    }

    public int parent(int i) { return seg.get(I, rec(i)); }
    public int flags(int i) { return seg.get(I, rec(i) + 4); }
    public long size(int i) { return seg.get(L, rec(i) + 8); }
    public long allocated(int i) { return seg.get(L, rec(i) + 16); }
    public long modified(int i) { return seg.get(L, rec(i) + 24); }
    public int firstChild(int i) { return seg.get(I, rec(i) + 40); }
    public int childCount(int i) { return seg.get(I, rec(i) + 44); }
    public boolean isDir(int i) { return (flags(i) & TreeBuilder.DIR) != 0; }

    public String name(int i) {
        var r = rec(i);
        var bytes = seg.asSlice(poolAt + seg.get(I, r + 32), seg.get(I, r + 36)).toArray(ValueLayout.JAVA_BYTE);
        return new String(bytes, StandardCharsets.UTF_8);
    }

    /// The root entry is named by the path that was scanned; the others by their own name.
    public String path(int i) {
        if (i == 0) return name(0);
        var base = path(parent(i));
        return base.endsWith("\\") ? base + name(i) : base + "\\" + name(i);
    }

    /// The entry for a path under the scanned root (case-insensitive, like Windows), or -1.
    public int find(String path) {
        var root = name(0);
        var rp = root.toLowerCase(Locale.ROOT).replace('/', '\\');
        var p = path.replace('/', '\\');
        if (!p.toLowerCase(Locale.ROOT).startsWith(rp)) return -1;
        var rest = p.substring(rp.length());
        var at = 0;
        for (var part : rest.split("\\\\")) {
            if (part.isEmpty()) continue;
            var found = -1;
            for (int c = firstChild(at), end = c + childCount(at); c >= 0 && c < end; c++)
                if (name(c).equalsIgnoreCase(part)) { found = c; break; }
            if (found < 0) return -1;
            at = found;
        }
        return at;
    }

    public long fileSize() { return seg.byteSize(); }

    @Override public void close() { arena.close(); }

    public static long sizeOnDisk(Path file) throws IOException { return Files.size(file); }
}
