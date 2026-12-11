package littlejlib.rammon.journal;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/// The watches in `watches.tsv`, one per line. Expired ones are dropped whenever the file is read.
public final class Watches {

    final Path file;

    public Watches(Path dir) { file = dir.resolve("watches.tsv"); }

    public List<Watch> active(Instant now) {
        var all = new ArrayList<Watch>();
        try {
            if (Files.exists(file)) for (var line : Files.readAllLines(file)) {
                try { all.add(Watch.parse(line)); } catch (RuntimeException broken) { }
            }
        } catch (IOException e) { throw new UncheckedIOException(e); }
        var live = all.stream().filter(w -> w.expires().isAfter(now)).toList();
        if (live.size() != all.size()) save(live);
        return live;
    }

    public void add(Watch w, Instant now) {
        var all = new ArrayList<>(active(now));
        all.add(w);
        save(all);
    }

    /** Removes the watch at this 1-based position in active(); false when there is none. */
    public boolean remove(int number, Instant now) {
        var all = new ArrayList<>(active(now));
        if (number < 1 || number > all.size()) return false;
        all.remove(number - 1);
        save(all);
        return true;
    }

    void save(List<Watch> all) {
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, all.stream().map(Watch::line).toList());
        } catch (IOException e) { throw new UncheckedIOException(e); }
    }
}
