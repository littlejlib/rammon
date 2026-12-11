package littlejlib.rammon.guard;

import jarrunner.jr.apputils.JrApp;
import littlejlib.rammon.journal.Journal;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/// `rammon claude hook | install | uninstall | status`.
public final class Claude {

    static final String USAGE = "Use: rammon claude install|uninstall|status [--config-dir <dir>]... | hook";

    public static int run(List<String> rest) throws IOException {
        var dir = Journal.defaultDir();
        var verb = rest.isEmpty() ? "" : rest.removeFirst();
        if (verb.equals("hook")) {
            var line = Hook.line(PressureGuard.statusFile(dir), System.currentTimeMillis());
            if (!line.isEmpty()) System.out.println(line);
            return 0;
        }
        var dirs = new ArrayList<Path>();
        for (var i = rest.indexOf("--config-dir"); i >= 0; i = rest.indexOf("--config-dir")) {
            rest.remove(i);
            if (i >= rest.size()) { System.err.println(USAGE); return 2; }
            dirs.add(Path.of(rest.remove(i)).toAbsolutePath().normalize());
        }
        var known = ConfigDirs.of(dir);
        var command = command();
        switch (verb) {
            case "install" -> {
                var targets = dirs.isEmpty() ? known.all() : dirs;
                for (var d : targets) { known.remember(d); System.out.println(d + ": " + new ClaudeHooks(d, command).install()); }
            }
            case "uninstall" -> known.all().stream().filter(d -> dirs.isEmpty() || dirs.contains(d))
                .forEach(d -> { try { System.out.println(d + ": " + new ClaudeHooks(d, command).uninstall()); } catch (IOException e) { System.out.println(d + ": " + e.getMessage()); } });
            case "status" -> {
                dirs.forEach(known::remember);
                for (var d : known.all()) System.out.println(d + ": " + switch (new ClaudeHooks(d, command).state()) {
                    case CURRENT -> "installed";
                    case STALE -> "installed, but the command is not this rammon's: run rammon claude install";
                    case ABSENT, NO_FILE -> "not installed";
                });
            }
            default -> { System.err.println(USAGE); return 2; }
        }
        return 0;
    }

    /// The command a settings.json runs. Forward slashes, because Claude Code runs hooks through a POSIX shell.
    static String command() {
        var exe = JrApp.exe().map(p -> p.toString().replace('\\', '/')).orElse("rammon");
        return (exe.contains(" ") ? "\"" + exe + "\"" : exe) + " claude hook";
    }

    /// Repairs every known entry; for `rammon update`.
    public static void repair() {
        try { run(new ArrayList<>(List.of("install"))); } catch (IOException | RuntimeException e) { System.err.println("rammon: could not repair the Claude Code hook: " + e.getMessage()); }
    }
}
