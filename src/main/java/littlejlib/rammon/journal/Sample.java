package littlejlib.rammon.journal;

import java.time.Instant;
import java.util.List;

/** One journal line. Sizes are bytes; tokens and compressed are -1 when unknown, boot is EPOCH when unknown, sensors is NONE when not taken. */
public record Sample(Instant time, long total, long available, long committed, long commitLimit, long pagedPool,
    long nonPagedPool, long tokens, Instant boot, long compressed, List<AppUse> apps, Sensors sensors) {

    public Sample(Instant time, long total, long available, long committed, long commitLimit, long pagedPool,
        long nonPagedPool, long tokens, Instant boot, long compressed, List<AppUse> apps) {
        this(time, total, available, committed, commitLimit, pagedPool, nonPagedPool, tokens, boot, compressed, apps, Sensors.NONE);
    }

    public boolean bootKnown() { return !boot.equals(Instant.EPOCH); }

    public long kernel() { return pagedPool + nonPagedPool; }
}
