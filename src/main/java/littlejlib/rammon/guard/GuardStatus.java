package littlejlib.rammon.guard;

import littlejlib.rammon.cli.Json;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Pattern;

/// What every session reads: one small file, rewritten each tick.
public record GuardStatus(long timeMs, int ramPercent, GuardSettings levels, String lastAction, List<long[]> claudes) {

    static final Pattern NUMBER = Pattern.compile("\"(timeMs|ramPercent|softPct)\":(\\d+)");

    public String json() {
        var list = claudes.stream().map(c -> Json.map("pid", c[0], "mb", c[1])).toList();
        return Json.of(Json.map("timeMs", timeMs, "ramPercent", ramPercent, "softPct", levels.soft(), "hardPct", levels.hard(),
            "lastAction", lastAction, "claudeCount", claudes.size(), "claudeMB", claudes.stream().mapToLong(c -> c[1]).sum(), "claudes", list));
    }

    public void write(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        var tmp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(tmp, json());
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    /// Only the three numbers the hook needs, or empty when the file is missing or unreadable.
    public static Optional<long[]> readNumbers(Path file) {
        try {
            var text = Files.readString(file);
            var found = new HashMap<String, Long>();
            var m = NUMBER.matcher(text);
            while (m.find()) found.put(m.group(1), Long.parseLong(m.group(2)));
            if (found.size() < 3) return Optional.empty();
            return Optional.of(new long[]{found.get("timeMs"), found.get("ramPercent"), found.get("softPct")});
        } catch (IOException | RuntimeException e) { return Optional.empty(); }
    }
}
