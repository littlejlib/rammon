package littlejlib.rammon.fx;

import littlejlib.rammon.journal.Journal;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/// Which figures each page shows and in which order, as the user left them: one `page=id,id,-hidden` line each.
final class FieldPrefs {

    record Field(String id, boolean on) {}

    final Path file;
    final Map<String, String> pages = new LinkedHashMap<>();

    FieldPrefs(Path file) {
        this.file = file;
        try {
            if (Files.exists(file)) for (var line : Files.readAllLines(file)) {
                var at = line.indexOf('=');
                if (at > 0) pages.put(line.substring(0, at), line.substring(at + 1));
            }
        } catch (IOException e) { e.printStackTrace(); }
    }

    static FieldPrefs own() { return new FieldPrefs(Journal.defaultDir().resolve("fields.txt")); }

    /// Every field of the page, shown or not. `usual` is what an untouched page shows, `all` everything it could.
    List<Field> fields(String page, List<String> usual, List<String> all) {
        var out = new LinkedHashMap<String, Boolean>();
        var saved = pages.get(page);
        if (saved != null) for (var word : saved.split(",")) {
            var id = word.startsWith("-") ? word.substring(1) : word;
            if (all.contains(id)) out.put(id, !word.startsWith("-"));
        }
        usual.forEach(id -> out.putIfAbsent(id, true));
        all.forEach(id -> out.putIfAbsent(id, false));
        return out.entrySet().stream().map(e -> new Field(e.getKey(), e.getValue())).toList();
    }

    List<String> shown(String page, List<String> usual, List<String> all) { return fields(page, usual, all).stream().filter(Field::on).map(Field::id).toList(); }

    void save(String page, List<Field> fields) {
        pages.put(page, String.join(",", fields.stream().map(f -> (f.on() ? "" : "-") + f.id()).toList()));
        write();
    }

    void reset(String page) {
        pages.remove(page);
        write();
    }

    void write() {
        try {
            Files.createDirectories(file.toAbsolutePath().getParent());
            Files.write(file, pages.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue()).toList());
        } catch (IOException e) { e.printStackTrace(); }
    }

    /// The list with the item at `from` moved to `to`.
    static <T> List<T> moved(List<T> list, int from, int to) {
        var out = new ArrayList<>(list);
        if (from < 0 || from >= out.size()) return out;
        var item = out.remove(from);
        out.add(Math.clamp(to, 0, out.size()), item);
        return out;
    }
}
