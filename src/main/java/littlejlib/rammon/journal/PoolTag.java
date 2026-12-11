package littlejlib.rammon.journal;

import java.util.Comparator;
import java.util.List;

/** Kernel pool use of one tag, a 4-letter label for the part of Windows or the driver that asked for the memory. */
public record PoolTag(String tag, long pagedBytes, long nonPagedBytes, long live) {

    public long bytes() { return pagedBytes + nonPagedBytes; }

    /** The biggest tags as text lines: size, paged part, live allocations. Toke is security tokens, so its count is the token count. */
    public static List<String> table(List<PoolTag> tags, int top) {
        return tags.stream().sorted(Comparator.comparingLong(PoolTag::bytes).reversed()).limit(top)
            .map(t -> "- " + t.tag() + ": " + Size.of(t.bytes()) + " (paged " + Size.of(t.pagedBytes()) + "), " + t.live() + " live"
                + (t.tag().equals("Toke") ? " (security tokens)" : "")).toList();
    }
}
