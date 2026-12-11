package littlejlib.rammon.guard;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/// Our UserPromptSubmit entry in one `settings.json`. Only the entry whose command is ours is touched; the rest of the file is kept byte for byte.
public final class ClaudeHooks {

    public enum State { CURRENT, STALE, ABSENT, NO_FILE }

    final Path file;
    final String command;

    public ClaudeHooks(Path configDir, String command) {
        file = configDir.resolve("settings.json");
        this.command = command;
    }

    static boolean ours(String raw) { return raw.contains("rammon") && raw.contains("claude hook"); }

    String group() { return "{\"hooks\": [{\"type\": \"command\", \"command\": " + JsonSpan.quote(command) + "}]}"; }

    String text() throws IOException { return Files.exists(file) ? Files.readString(file) : ""; }

    /// Every command string of ours: the node of the string, and the hook element and group holding it.
    record Found(JsonSpan command, JsonSpan hook, JsonSpan hooks, int index, JsonSpan group, JsonSpan groups, int groupIndex) {}

    List<Found> find(String text, JsonSpan root) {
        var out = new ArrayList<Found>();
        var hooks = root.get("hooks");
        var groups = hooks == null ? null : hooks.get("UserPromptSubmit");
        if (groups == null || groups.kind != '[') return out;
        for (var g = 0; g < groups.kids.size(); g++) {
            var group = groups.kids.get(g);
            var inner = group.kind == '{' ? group.get("hooks") : null;
            if (inner == null || inner.kind != '[') continue;
            for (var h = 0; h < inner.kids.size(); h++) {
                var c = inner.kids.get(h).kind == '{' ? inner.kids.get(h).get("command") : null;
                if (c != null && c.kind == 's' && ours(c.raw(text))) out.add(new Found(c, inner.kids.get(h), inner, h, group, groups, g));
            }
        }
        return out;
    }

    public State state() throws IOException {
        if (!Files.exists(file)) return State.NO_FILE;
        var text = text();
        var found = find(text, JsonSpan.parse(text));
        if (found.isEmpty()) return State.ABSENT;
        return found.stream().allMatch(f -> f.command().raw(text).equals(JsonSpan.quote(command))) ? State.CURRENT : State.STALE;
    }

    /// Adds or repairs the entry; returns what was done.
    public String install() throws IOException {
        var text = text();
        if (text.isBlank()) return write("{\n  \"hooks\": {\n    \"UserPromptSubmit\": [\n      " + group() + "\n    ]\n  }\n}\n", "installed");
        var root = JsonSpan.parse(text);
        if (root.kind != '{') throw new IOException(file + " is not a JSON object");
        var found = find(text, root);
        if (!found.isEmpty()) {
            if (state() == State.CURRENT) return "already installed";
            var f = found.getFirst();
            return write(JsonEdit.replace(text, f.command(), JsonSpan.quote(command)), "repaired");
        }
        var hooks = root.get("hooks");
        if (hooks == null) return write(JsonEdit.addElement(text, root, "hooks", "{\"UserPromptSubmit\": [" + group() + "]}"), "installed");
        if (hooks.kind != '{') throw new IOException("\"hooks\" in " + file + " is not an object");
        var groups = hooks.get("UserPromptSubmit");
        if (groups == null) return write(JsonEdit.addElement(text, hooks, "UserPromptSubmit", "[" + group() + "]"), "installed");
        if (groups.kind != '[') throw new IOException("\"UserPromptSubmit\" in " + file + " is not a list");
        return write(JsonEdit.addElement(text, groups, null, group()), "installed");
    }

    public String uninstall() throws IOException {
        if (!Files.exists(file)) return "nothing to remove";
        var text = text();
        var removed = 0;
        for (var found = find(text, JsonSpan.parse(text)); !found.isEmpty(); found = find(text, JsonSpan.parse(text)), removed++) {
            var f = found.getFirst();
            text = f.hooks().kids.size() == 1 ? JsonEdit.remove(text, f.groups(), f.groupIndex()) : JsonEdit.remove(text, f.hooks(), f.index());
        }
        return removed == 0 ? "nothing to remove" : write(text, "removed");
    }

    String write(String text, String done) throws IOException {
        Files.createDirectories(file.getParent());
        if (Files.exists(file)) Files.copy(file, file.resolveSibling("settings.json.rammon-backup"), StandardCopyOption.REPLACE_EXISTING);
        JsonSpan.parse(text);
        var tmp = file.resolveSibling("settings.json.rammon-tmp");
        Files.writeString(tmp, text);
        Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        return done;
    }
}
