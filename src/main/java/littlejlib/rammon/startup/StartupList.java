package littlejlib.rammon.startup;

import littlejlib.rammon.journal.*;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

import static littlejlib.rammon.cli.Json.map;

/// The disabled list: startup-disabled.json in rammon's folder, one object per entry taken out, enough to put it back.
public final class StartupList {

    final Path file = Journal.defaultDir().resolve("startup-disabled.json");
    public final Path parking = Journal.defaultDir().resolve("startup-disabled");

    public List<StartupEntry> read() {
        try {
            if (!Files.exists(file)) return new ArrayList<>();
            var out = new ArrayList<StartupEntry>();
            for (var o : (List<?>) Json.parse(Files.readString(file))) {
                var m = (Map<?, ?>) o;
                out.add(new StartupEntry((String) m.get("kind"), (String) m.get("name"), (String) m.get("command"), (String) m.get("where"), false));
            }
            return out;
        } catch (IOException | RuntimeException e) { throw new IllegalStateException("cannot read " + file + ": " + e.getMessage()); }
    }

    public void write(List<StartupEntry> list) throws IOException {
        Files.createDirectories(file.getParent());
        Files.writeString(file, littlejlib.rammon.cli.Json.of(list.stream().map(e ->
            map("kind", e.kind(), "name", e.name(), "command", e.command(), "where", e.where())).toList()));
    }
}
