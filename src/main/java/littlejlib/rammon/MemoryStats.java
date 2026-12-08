package littlejlib.rammon;

/// One reading, all in bytes.
public record MemoryStats(long total, long available, long committed, long commitLimit, long pagedPool, long nonPagedPool) {

    public MemoryStats {
        if (total <= 0 || available < 0 || available > total) throw new IllegalArgumentException("bad reading: " + available + " of " + total);
    }

    public long used() { return total - available; }

    public int percent() { return (int) Math.round(used() * 100.0 / total); }
}
