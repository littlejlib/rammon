package littlejlib.rammon.guard;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/// The Claude Code configuration folders rammon knows: the default one, the one in CLAUDE_CONFIG_DIR, and every one it was asked to install into.
final class ConfigDirs {

    final Path list;

    ConfigDirs(Path list) { this.list = list; }

    static ConfigDirs of(Path rammonDir) { return new ConfigDirs(rammonDir.resolve("claude-config-dirs.txt")); }

    List<Path> all() throws IOException {
        var found = new LinkedHashSet<Path>();
        found.add(Path.of(System.getProperty("user.home"), ".claude"));
        var env = System.getenv("CLAUDE_CONFIG_DIR");
        if (env != null && !env.isBlank()) found.add(Path.of(env).toAbsolutePath().normalize());
        if (Files.exists(list)) Files.readAllLines(list).stream().map(String::strip).filter(l -> !l.isEmpty()).map(Path::of).forEach(found::add);
        return List.copyOf(found);
    }

    void remember(Path dir) {
        try {
            if (all().contains(dir)) return;
            Files.createDirectories(list.getParent());
            Files.writeString(list, dir + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) { throw new java.io.UncheckedIOException(e); }
    }
}
