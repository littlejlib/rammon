package littlejlib.rammon.guest;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/// The Windows Subsystem for Android, reached with adb on its loopback port. A stopped subsystem is left stopped.
public final class Wsa {

    static final String PORT = "58526";

    static boolean installed() {
        var packages = Path.of(System.getenv().getOrDefault("LOCALAPPDATA", System.getProperty("user.home")), "Packages");
        try (var s = Files.newDirectoryStream(packages, "MicrosoftCorporationII.WindowsSubsystemForAndroid*")) { return s.iterator().hasNext(); }
        catch (java.io.IOException e) { return false; }
    }

    /// adb from the PATH, or from a platform-tools folder inside a PATH folder.
    static Optional<String> adb() {
        for (var dir : System.getenv().getOrDefault("PATH", "").split(File.pathSeparator)) {
            if (dir.isBlank()) continue;
            for (var candidate : List.of(Path.of(dir, "adb.exe"), Path.of(dir, "platform-tools", "adb.exe"))) if (Files.isRegularFile(candidate)) return Optional.of(candidate.toString());
        }
        return Optional.empty();
    }

    public static Optional<Guest> read(Cmd.Run cmd, boolean running) {
        if (!installed()) return Optional.empty();
        if (!running) return Optional.of(Guest.of("wsa", "Android, WSA", "stopped", List.of(), ""));
        var adb = adb();
        if (adb.isEmpty()) return Optional.of(Guest.of("wsa", "Android, WSA", "unreachable", List.of(), "adb was not found on the PATH, so nothing can be read inside"));
        var target = "127.0.0.1:" + PORT;
        var connect = cmd.run(10, Cmd.UTF8, adb.get(), "connect", target);
        if (!connect.out().contains("connected")) return Optional.of(Guest.of("wsa", "Android, WSA", "unreachable", List.of(),
            "adb could not connect to " + target + " (developer mode off, or the subsystem is still starting): " + Wsl.first(connect.out())));
        var mem = cmd.run(30, Cmd.UTF8, adb.get(), "-s", target, "shell", "dumpsys meminfo | head -60");
        var top = cmd.run(30, Cmd.UTF8, adb.get(), "-s", target, "shell", "top -b -n 1 -m 3 -o PID,%CPU,RES,ARGS 2>/dev/null; cat /proc/loadavg; cat /proc/pressure/memory 2>/dev/null");
        return Optional.of(new Guest("wsa", "Android, WSA", "running", List.of(), Parse.dumpsysMeminfo(mem.out()), Parse.linuxPressure(top.out()), loadOf(top.out()),
            androidTop(top.out()), Guest.Host.NONE, ""));
    }

    static String loadOf(String out) {
        for (var line : out.split("\\R")) if (line.matches("[0-9.]+ [0-9.]+ [0-9.]+ .*")) return Parse.load(line);
        return "";
    }

    /// Android top with `-o PID,%CPU,RES,ARGS`: pid, cpu, resident, name.
    static List<Guest.Proc> androidTop(String out) {
        var rows = new ArrayList<Guest.Proc>();
        var inRows = false;
        for (var line : out.split("\\R")) {
            var f = line.strip().split("\\s+", 4);
            if (f[0].equals("PID")) { inRows = true; continue; }
            if (!inRows || f.length < 4 || rows.size() >= 3) continue;
            try { rows.add(new Guest.Proc(f[3], Double.parseDouble(f[1]), Parse.size(f[2]))); } catch (NumberFormatException e) { inRows = false; }
        }
        return rows;
    }

    private Wsa() {}
}
