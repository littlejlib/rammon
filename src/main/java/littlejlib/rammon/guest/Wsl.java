package littlejlib.rammon.guest;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/// WSL2 distros: listed by `wsl -l -v` (which starts nothing), measured only inside a distro that is already Running.
public final class Wsl {

    record Distro(String name, String state, int version, boolean isDefault) {}

    /// The `wsl -l -v` table (UTF-16 text, NUL characters dropped by the caller or here).
    static List<Distro> list(String out) {
        var rows = new ArrayList<Distro>();
        for (var line : out.replace("\0", "").split("\\R")) {
            var d = line.startsWith("*");
            var f = line.replace("*", " ").strip().split("\\s+");
            if (f.length < 3 || f[0].equals("NAME")) continue;
            try { rows.add(new Distro(String.join(" ", Arrays.copyOfRange(f, 0, f.length - 2)), f[f.length - 2], Integer.parseInt(f[f.length - 1]), d)); }
            catch (NumberFormatException e) { /* a message line, not a distro */ }
        }
        return rows;
    }

    /// The `[wsl2]` section of .wslconfig as readable cap lines, with what WSL does when a key is missing.
    static List<String> config(Path file) {
        var keys = new LinkedHashMap<String, String>();
        try {
            var wsl2 = false;
            for (var line : Files.readAllLines(file)) {
                var l = line.strip();
                if (l.startsWith("[")) wsl2 = l.equalsIgnoreCase("[wsl2]");
                else if (wsl2 && l.contains("=") && !l.startsWith("#") && !l.startsWith(";")) keys.put(l.substring(0, l.indexOf('=')).strip().toLowerCase(), l.substring(l.indexOf('=') + 1).strip());
            }
        } catch (java.io.IOException e) { /* no file: the defaults */ }
        var out = new ArrayList<String>();
        out.add("memory cap " + keys.getOrDefault("memory", "default (half of the host RAM)"));
        out.add("swap " + keys.getOrDefault("swap", "default (a quarter of the host RAM)") + (keys.containsKey("swapfile") ? " in " + keys.get("swapfile").replace("\\\\", "\\") : ""));
        out.add("processors " + keys.getOrDefault("processors", "default (all)"));
        return out;
    }

    static final String SCRIPT = "echo @@free; free -b; echo @@psi; cat /proc/pressure/memory 2>/dev/null; echo @@load; cat /proc/loadavg; echo @@top; top -b -n 1 -w 200 2>/dev/null | head -20";

    public static List<Guest> read(Cmd.Run cmd, Path wslconfig) {
        var listed = cmd.run(15, Cmd.UTF16, "wsl.exe", "-l", "-v");
        var distros = listed.ok() ? list(listed.out()) : List.<Distro>of();
        var settings = config(wslconfig);
        var guests = new ArrayList<Guest>();
        for (var d : distros) {
            var name = d.name();
            var state = d.state().equalsIgnoreCase("Running") ? "running" : d.state().equalsIgnoreCase("Stopped") ? "stopped" : d.state().toLowerCase();
            var base = Guest.of(name, "linux, WSL" + d.version(), state, settings, d.isDefault() ? "default distro" : "");
            if (!state.equals("running")) { guests.add(base); continue; }
            var run = cmd.run(30, Cmd.UTF8, "wsl.exe", "-d", name, "--exec", "sh", "-c", SCRIPT);
            if (!run.ok()) { guests.add(new Guest(name, base.kind(), "unreachable", settings, Guest.Mem.NONE, "", "", List.of(), Guest.Host.NONE, "wsl.exe could not run a command inside it: " + first(run.out()))); continue; }
            var s = Parse.sections(run.out());
            guests.add(new Guest(name, base.kind(), "running", settings, Parse.free(s.getOrDefault("free", "")), Parse.linuxPressure(s.getOrDefault("psi", "")),
                Parse.load(s.getOrDefault("load", "")), Parse.linuxTop(s.getOrDefault("top", ""), 3), Guest.Host.NONE, base.note()));
        }
        return guests;
    }

    static String first(String s) { var t = s.replace("\0", "").strip(); return t.length() > 120 ? t.substring(0, 120) : t; }

    private Wsl() {}
}
