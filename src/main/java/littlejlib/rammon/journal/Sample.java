package littlejlib.rammon.journal;

import java.time.Instant;
import java.util.List;

/** One journal line. Sizes are bytes; tokens and compressed are -1 when unknown, boot is EPOCH when unknown. */
public record Sample(Instant time, long total, long available, long committed, long commitLimit, long pagedPool,
    long nonPagedPool, long tokens, Instant boot, long compressed, List<AppUse> apps) {

    public boolean bootKnown() { return !boot.equals(Instant.EPOCH); }

    public long kernel() { return pagedPool + nonPagedPool; }
}
