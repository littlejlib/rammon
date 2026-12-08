package littlejlib.rammon.cli;

import littlejlib.rammon.*;
import littlejlib.rammon.journal.*;

import java.util.*;

import static littlejlib.rammon.cli.Json.*;

/// Two readings of the kernel pool and the security token count, and what they suggest.
public final class Leak {

    static final long HIGH_PAGED = 3L << 30, HIGH_NON_PAGED = 2L << 30, HIGH_TOKENS = 100_000, TOKENS_PER_MINUTE = 60, TOKENS_MATTER = 20_000;
    static final long POOL_BYTES_PER_MINUTE = 20L << 20;

    record Reading(long paged, long nonPaged, long tokens) {}

    static Reading read(MemoryProbe memory, PoolProbe pool) {
        var m = memory.read();
        return new Reading(m.pagedPool(), m.nonPagedPool(),
            pool.tags().stream().filter(t -> t.tag().equals("Toke")).mapToLong(PoolTag::live).findFirst().orElse(-1));
    }

    static List<String> findings(Reading first, Reading last, int seconds) {
        var perMinute = 60.0 / seconds;
        var found = new ArrayList<String>();
        if (last.paged() > HIGH_PAGED) found.add("paged pool is high");
        if (last.nonPaged() > HIGH_NON_PAGED) found.add("non-paged pool is high");
        if (last.tokens() > HIGH_TOKENS) found.add("security token count is high");
        if ((last.paged() + last.nonPaged() - first.paged() - first.nonPaged()) * perMinute > POOL_BYTES_PER_MINUTE) found.add("kernel pool is growing fast");
        if (last.tokens() > TOKENS_MATTER && (last.tokens() - first.tokens()) * perMinute > TOKENS_PER_MINUTE) found.add("security tokens are growing");
        return found;
    }

    public static String run(MemoryProbe memory, PoolProbe pool, int seconds, boolean json) throws InterruptedException {
        var first = read(memory, pool);
        Thread.sleep(seconds * 1000L);
        var last = read(memory, pool);
        var found = findings(first, last, seconds);
        var verdict = found.isEmpty() ? "no sign of a kernel leak" : "possible kernel leak";
        if (json) return Json.of(map("verdict", verdict, "findings", found, "seconds", seconds,
            "pagedPoolMB", mb(last.paged()), "pagedPoolChangeMB", mb(last.paged() - first.paged()),
            "nonPagedPoolMB", mb(last.nonPaged()), "nonPagedPoolChangeMB", mb(last.nonPaged() - first.nonPaged()),
            "tokens", last.tokens(), "tokensChange", last.tokens() - first.tokens()));
        return String.format("Verdict: %s%s%nWatched %d s.%nPaged pool     %d MB (change %+d)%nNon-paged pool %d MB (change %+d)%nTokens         %d (change %+d)",
            verdict, found.isEmpty() ? "" : ": " + String.join(", ", found), seconds, mb(last.paged()), mb(last.paged() - first.paged()),
            mb(last.nonPaged()), mb(last.nonPaged() - first.nonPaged()), last.tokens(), last.tokens() - first.tokens());
    }
}
