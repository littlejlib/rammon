package littlejlib.rammon;

import java.time.*;

/// Due once per idle period: after the app has been out of front long enough, until it is used again.
final class IdlePeriod {

    final Duration needed;
    Instant since;
    boolean done;

    IdlePeriod(Duration needed) { this.needed = needed; }

    boolean due(Instant now, boolean running, boolean inFront) {
        if (!running || inFront) {
            since = null;
            done = false;
            return false;
        }
        if (since == null) since = now;
        return !done && Duration.between(since, now).compareTo(needed) >= 0;
    }

    void done() { done = true; }
}
