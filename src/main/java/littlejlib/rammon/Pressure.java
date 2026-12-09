package littlejlib.rammon;

import java.time.Duration;
import java.time.Instant;

/// Critical memory pressure, reported once per episode: it must last HOLD to count, and must clear by a margin to end.
public final class Pressure {

    static final Duration HOLD = Duration.ofSeconds(20);

    Instant since;
    boolean reported;

    public boolean report(MemoryStats s, Instant now) {
        if (over(s, 5, 90)) {
            if (since == null) since = now;
            if (reported || Duration.between(since, now).compareTo(HOLD) < 0) return false;
            reported = true;
            return true;
        }
        since = null;
        if (!over(s, 8, 85)) reported = false;
        return false;
    }

    static boolean over(MemoryStats s, int availablePercent, int committedPercent) {
        return s.available() < s.total() / 100 * availablePercent || s.committed() > s.commitLimit() / 100 * committedPercent;
    }
}
