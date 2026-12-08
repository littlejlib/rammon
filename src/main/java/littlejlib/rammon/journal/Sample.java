package littlejlib.rammon.journal;

import java.time.Instant;
import java.util.List;

/** One journal line. Sizes are bytes; tokens is -1 when unknown. */
public record Sample(Instant time, long total, long available, long committed, long commitLimit, long pagedPool,
    long nonPagedPool, long tokens, List<AppUse> apps) {

    public long kernel() { return pagedPool + nonPagedPool; }
}
