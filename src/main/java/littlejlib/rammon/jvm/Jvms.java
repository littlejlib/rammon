package littlejlib.rammon.jvm;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/// The JVMs of the current user, found from their hsperfdata files. A JVM that publishes none (started with -XX:-UsePerfData, or a native image) is not seen.
public final class Jvms {

    static Path dir() { return Path.of(System.getProperty("java.io.tmpdir"), "hsperfdata_" + System.getProperty("user.name")); }

    public static Optional<Jvm> read(long pid) {
        if (ProcessHandle.of(pid).isEmpty()) return Optional.empty();
        try {
            var counters = PerfData.parse(Files.readAllBytes(dir().resolve(Long.toString(pid))));
            return counters.isEmpty() ? Optional.empty() : Optional.of(Jvm.of(pid, counters));
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    public static List<Jvm> list() {
        try (var files = Files.list(dir())) {
            return files.map(f -> f.getFileName().toString()).filter(n -> n.chars().allMatch(Character::isDigit))
                .map(n -> read(Long.parseLong(n))).flatMap(Optional::stream).sorted(Comparator.comparingLong(Jvm::pid)).toList();
        } catch (IOException e) {
            return List.of();
        }
    }
}
