package littlejlib.rammon.cleanup;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.Instant;
import java.util.*;

/// Walks one class. A dry run only counts. A real run deletes files past the age limit, never follows links,
/// and leaves a file that is held open (the delete fails) or a folder that is still in use.
public final class Sweep {

    public record Result(long files, long bytes, long tooNew, long held, boolean exists) {}

    long files, bytes, tooNew, held;
    final boolean delete;
    final Instant cutoff;
    final TempClass c;
    final List<Path> keep;

    Sweep(TempClass c, boolean delete, List<Path> keep) {
        this.c = c; this.delete = delete; this.keep = keep;
        this.cutoff = Instant.now().minus(c.age());
    }

    /// Paths that are never touched: the folder rammon works in, and any path naming the current Claude Code session.
    public static List<Path> protectedPaths() {
        var keep = new ArrayList<Path>(List.of(Path.of(System.getProperty("user.home"), "littlejlib", "rammon").toAbsolutePath()));
        System.getenv().entrySet().stream().filter(e -> e.getKey().equals("RAMMON_KEEP")).forEach(e ->
            Arrays.stream(e.getValue().split(";")).filter(s -> !s.isBlank()).forEach(s -> keep.add(Path.of(s).toAbsolutePath())));
        return keep;
    }

    boolean kept(Path p) {
        var session = System.getenv("CLAUDE_CODE_SESSION_ID");
        return keep.stream().anyMatch(p::startsWith) || session != null && !session.isBlank() && p.toString().contains(session);
    }

    public static Result run(TempClass c, boolean delete, List<Path> keep) {
        var s = new Sweep(c, delete, keep);
        var exists = false;
        for (var root : c.roots()) exists |= s.walk(root);
        return new Result(s.files, s.bytes, s.tooNew, s.held, exists);
    }

    boolean walk(Path root) {
        if (!Files.isDirectory(root, LinkOption.NOFOLLOW_LINKS)) return false;
        try {
            Files.walkFileTree(root, new SimpleFileVisitor<>() {
                @Override public FileVisitResult preVisitDirectory(Path d, BasicFileAttributes a) {
                    return a.isDirectory() && !kept(d) ? FileVisitResult.CONTINUE : FileVisitResult.SKIP_SUBTREE;
                }
                @Override public FileVisitResult visitFile(Path f, BasicFileAttributes a) {
                    if (!a.isRegularFile() || kept(f) || !c.match().test(f)) return FileVisitResult.CONTINUE;
                    if (a.lastModifiedTime().toInstant().isAfter(cutoff)) { tooNew++; return FileVisitResult.CONTINUE; }
                    if (!delete) { files++; bytes += a.size(); return FileVisitResult.CONTINUE; }
                    try { Files.delete(f); files++; bytes += a.size(); } catch (IOException e) { held++; }
                    return FileVisitResult.CONTINUE;
                }
                @Override public FileVisitResult visitFileFailed(Path f, IOException e) { held++; return FileVisitResult.CONTINUE; }
                @Override public FileVisitResult postVisitDirectory(Path d, IOException e) {
                    if (delete && !d.equals(root) && !kept(d)) try { Files.delete(d); } catch (IOException ignored) { }
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ignored) { }
        return true;
    }
}
