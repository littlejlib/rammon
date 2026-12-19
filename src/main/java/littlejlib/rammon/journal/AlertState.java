package littlejlib.rammon.journal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Remembers when each condition was last seen, so it is announced again only after three quiet days, a temperature after one quiet hour. */
final class AlertState {

    static final Duration QUIET = Duration.ofDays(3), HOT_QUIET = Duration.ofHours(1);

    final Path file;

    AlertState(Path dir) { file = dir.resolve("alerts.tsv"); }

    List<Alert> fresh(List<Alert> active, Instant now) {
        var seen = load();
        seen.entrySet().removeIf(e -> Duration.between(e.getValue(), now).compareTo(TooHot.KEYS.contains(e.getKey()) ? HOT_QUIET : QUIET) > 0);
        var out = active.stream().filter(a -> !seen.containsKey(a.key())).toList();
        active.forEach(a -> seen.put(a.key(), now));
        save(seen);
        return out;
    }

    Map<String, Instant> load() {
        var map = new HashMap<String, Instant>();
        if (!Files.exists(file)) return map;
        try {
            for (var line : Files.readAllLines(file)) {
                var parts = line.split("\t");
                if (parts.length == 2) map.put(parts[0], Instant.parse(parts[1]));
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        return map;
    }

    void save(Map<String, Instant> map) {
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, map.entrySet().stream().map(e -> e.getKey() + "\t" + e.getValue()).toList());
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
