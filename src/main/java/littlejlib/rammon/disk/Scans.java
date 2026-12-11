package littlejlib.rammon.disk;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.LongConsumer;
import java.util.stream.Stream;

/// The folder of saved scans: at most two per scanned root, the newest and the one before it (for growth).
public final class Scans {

    public static final int KEEP = 2;
    private final Path dir;

    public Scans(Path dir) { this.dir = dir; }

    public record Saved(Path file, String key, long bytes) {}

    static String key(Path root) {
        return root.toAbsolutePath().normalize().toString().toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]+", "_").replaceAll("^_|_$", "");
    }

    /// Scans, saves, and deletes the scans beyond the newest two of that root. Returns the saved file.
    public Path scan(Path root, LongConsumer progress) throws IOException {
        Files.createDirectories(dir);
        var result = PlainScan.run(root, progress);
        var k = key(root);
        var file = dir.resolve(k + "--" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")) + ".rmdk");
        DiskStore.write(result.tree(), result.info(), file);
        prune(k);
        return file;
    }

    /// Saved scans of one root, newest first.
    public List<Saved> of(String key) throws IOException {
        if (!Files.isDirectory(dir)) return List.of();
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.getFileName().toString().startsWith(key + "--") && p.toString().endsWith(".rmdk"))
                .sorted(Comparator.comparing((Path p) -> p.getFileName().toString()).reversed())
                .map(p -> new Saved(p, key, size(p))).toList();
        }
    }

    public List<Saved> all() throws IOException {
        if (!Files.isDirectory(dir)) return List.of();
        try (Stream<Path> s = Files.list(dir)) {
            return s.filter(p -> p.toString().endsWith(".rmdk")).sorted().map(p -> {
                var n = p.getFileName().toString();
                return new Saved(p, n.substring(0, n.indexOf("--")), size(p));
            }).toList();
        }
    }

    void prune(String key) throws IOException {
        var old = new ArrayList<>(of(key));
        while (old.size() > KEEP) Files.deleteIfExists(old.removeLast().file());
    }

    /// The newest scan whose root contains `path`, or empty. A scan of C:\ answers for C:\Users.
    public java.util.Optional<Saved> covering(Path path) throws IOException {
        var want = path.toAbsolutePath().normalize().toString().toLowerCase(Locale.ROOT);
        var best = java.util.Optional.<Saved>empty();
        var bestLen = -1;
        for (var s : all()) {
            try (var store = DiskStore.open(s.file())) {
                var root = store.name(0).toLowerCase(Locale.ROOT);
                var inside = want.equals(root) || want.startsWith(root.endsWith("\\") ? root : root + "\\");
                if (inside && (root.length() > bestLen || (root.length() == bestLen && best.isPresent() && s.file().compareTo(best.get().file()) > 0))) {
                    best = java.util.Optional.of(s);
                    bestLen = root.length();
                }
            } catch (IOException | IllegalArgumentException ignored) {}
        }
        return best;
    }

    private static long size(Path p) {
        try { return Files.size(p); } catch (IOException e) { return 0; }
    }

    public long totalBytes() throws IOException { return all().stream().mapToLong(Saved::bytes).sum(); }
}
