package littlejlib.rammon.journal;

public record PoolTag(String tag, long pagedBytes, long nonPagedBytes, long live) {

    public long bytes() { return pagedBytes + nonPagedBytes; }
}
