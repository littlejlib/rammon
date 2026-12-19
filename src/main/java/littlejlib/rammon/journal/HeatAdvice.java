package littlejlib.rammon.journal;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/// The heat alerts that hold right now, as one line in a file that the Claude Code hook reads.
public final class HeatAdvice {

    static final String FILE = "heat-advice.txt";

    static void write(Path dir, List<Alert> active, long nowMs) {
        var hot = active.stream().filter(a -> TooHot.KEYS.contains(a.key())).map(Alert::title).collect(Collectors.joining("; "));
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(FILE), nowMs + "\n" + (hot.isEmpty() ? "" : hot + ". Avoid heavy builds and parallel jobs until this clears; check with: rammon now"));
        } catch (IOException ignored) { }
    }

    /// Empty when nothing is hot, or the file is missing or older than `maxAgeMs`.
    public static String read(Path dir, long nowMs, long maxAgeMs) {
        try {
            var lines = Files.readAllLines(dir.resolve(FILE));
            return lines.size() < 2 || nowMs - Long.parseLong(lines.get(0)) > maxAgeMs ? "" : lines.get(1);
        } catch (IOException | NumberFormatException unavailable) { return ""; }
    }
}
