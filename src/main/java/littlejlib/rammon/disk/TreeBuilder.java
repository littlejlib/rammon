package littlejlib.rammon.disk;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/// Collects a scan as flat arrays (parents always before their children), then sums the folders and lays the entries out
/// breadth first, so the children of a folder are one range, biggest first. Millions of entries stay in primitive arrays.
public final class TreeBuilder {

    public static final int DIR = 1, REPARSE = 2, WINDOWS_OWNED = 4, UNREADABLE = 8;

    int n;
    int[] parent = new int[64], flags = new int[64], nameOff = new int[64], nameLen = new int[64];
    long[] size = new long[64], alloc = new long[64], mtime = new long[64];
    byte[] pool = new byte[1024];
    int poolLen;

    public int count() { return n; }

    /// Adds an entry under `parent` (-1 for the root) and returns its index.
    public int add(int parent, String name, long size, long alloc, long mtimeMillis, int flags) {
        if (n == this.parent.length) grow();
        var bytes = name.getBytes(StandardCharsets.UTF_8);
        if (poolLen + bytes.length > pool.length) pool = Arrays.copyOf(pool, Math.max(pool.length * 2, poolLen + bytes.length));
        System.arraycopy(bytes, 0, pool, poolLen, bytes.length);
        this.parent[n] = parent;
        this.flags[n] = flags;
        this.nameOff[n] = poolLen;
        this.nameLen[n] = bytes.length;
        this.size[n] = size;
        this.alloc[n] = alloc;
        this.mtime[n] = mtimeMillis;
        poolLen += bytes.length;
        return n++;
    }

    /// Appends another small tree: its entry 0 gets `parent` as its parent, the rest keep their shape.
    void adopt(TreeBuilder sub, int parent) {
        var base = n;
        for (var i = 0; i < sub.n; i++) {
            if (n == this.parent.length) grow();
            if (poolLen + sub.nameLen[i] > pool.length) pool = Arrays.copyOf(pool, Math.max(pool.length * 2, poolLen + sub.nameLen[i]));
            System.arraycopy(sub.pool, sub.nameOff[i], pool, poolLen, sub.nameLen[i]);
            this.parent[n] = sub.parent[i] < 0 ? parent : sub.parent[i] + base;
            flags[n] = sub.flags[i];
            nameOff[n] = poolLen;
            nameLen[n] = sub.nameLen[i];
            size[n] = sub.size[i];
            alloc[n] = sub.alloc[i];
            mtime[n] = sub.mtime[i];
            poolLen += sub.nameLen[i];
            n++;
        }
    }

    private void grow() {
        var c = n * 2;
        parent = Arrays.copyOf(parent, c);
        flags = Arrays.copyOf(flags, c);
        nameOff = Arrays.copyOf(nameOff, c);
        nameLen = Arrays.copyOf(nameLen, c);
        size = Arrays.copyOf(size, c);
        alloc = Arrays.copyOf(alloc, c);
        mtime = Arrays.copyOf(mtime, c);
    }

    /// Folder sizes are the sum of everything below them.
    void sum() {
        for (var i = n - 1; i > 0; i--) {
            var p = parent[i];
            size[p] += size[i];
            alloc[p] += alloc[i];
        }
    }

    /// The new position of every entry: root first, then each folder's children together, biggest allocation first.
    int[] layout(int[] firstChild, int[] childCount) {
        var start = new int[n + 1];
        for (var i = 1; i < n; i++) start[parent[i] + 1]++;
        for (var i = 0; i < n; i++) start[i + 1] += start[i];
        var fill = Arrays.copyOf(start, n);
        var kids = new int[Math.max(0, n - 1)];
        for (var i = 1; i < n; i++) kids[fill[parent[i]]++] = i;
        var order = new int[n];
        var next = 1;
        for (var pos = 0; pos < n; pos++) {
            var old = order[pos];
            var from = start[old];
            var to = start[old + 1];
            sortBySize(kids, from, to);
            firstChild[pos] = to == from ? -1 : next;
            childCount[pos] = to - from;
            for (var k = from; k < to; k++) order[next++] = kids[k];
        }
        return order;
    }

    private void sortBySize(int[] kids, int from, int to) {
        if (to - from < 2) return;
        var boxed = new Integer[to - from];
        for (var k = from; k < to; k++) boxed[k - from] = kids[k];
        Arrays.sort(boxed, (a, b) -> Long.compare(alloc[b], alloc[a]));
        for (var k = from; k < to; k++) kids[k] = boxed[k - from];
    }
}
