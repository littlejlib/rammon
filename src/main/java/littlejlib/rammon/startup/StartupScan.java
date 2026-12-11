package littlejlib.rammon.startup;

import littlejlib.rammon.journal.Json;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/// Everything that starts at logon, read without elevation: Run keys, startup folders, logon tasks, automatic services.
public final class StartupScan {

    static final String RUN = "\\Software\\Microsoft\\Windows\\CurrentVersion\\Run";

    public static List<StartupEntry> all() {
        var all = new ArrayList<StartupEntry>();
        all.addAll(runKey("HKCU", "run-user"));
        all.addAll(runKey("HKLM", "run-machine"));
        all.addAll(folder(Path.of(System.getenv("APPDATA"), "Microsoft\\Windows\\Start Menu\\Programs\\Startup"), "folder-user"));
        all.addAll(folder(Path.of(System.getenv().getOrDefault("ProgramData", "C:\\ProgramData"), "Microsoft\\Windows\\Start Menu\\Programs\\StartUp"), "folder-machine"));
        all.addAll(tasks());
        all.addAll(services());
        return all;
    }

    static List<StartupEntry> runKey(String hive, String kind) {
        var key = hive + RUN;
        var out = new ArrayList<StartupEntry>();
        for (var line : Cmd.run("reg", "query", key).text().split("\\R")) {
            var m = java.util.regex.Pattern.compile("^\\s{4}(.+?)\\s{4}REG_(?:EXPAND_)?SZ\\s{4}(.*)$").matcher(line);
            if (m.matches()) out.add(new StartupEntry(kind, m.group(1), m.group(2), key, true));
        }
        return out;
    }

    static List<StartupEntry> folder(Path dir, String kind) {
        var out = new ArrayList<StartupEntry>();
        if (!Files.isDirectory(dir)) return out;
        try (var s = Files.newDirectoryStream(dir)) {
            for (var f : s) if (!f.getFileName().toString().equalsIgnoreCase("desktop.ini")) out.add(new StartupEntry(kind, f.getFileName().toString(), f.toString(), dir.toString(), true));
        } catch (IOException ignored) { }
        return out;
    }

    /// Tasks that run at logon, from schtasks' CSV; the columns are found by header text, which is how the CSV repeats per folder.
    static List<StartupEntry> tasks() {
        var out = new ArrayList<StartupEntry>();
        var header = new ArrayList<String>();
        for (var line : Cmd.run("schtasks", "/query", "/fo", "csv", "/v").text().split("\\R")) {
            var f = csv(line);
            if (f.size() < 10) continue;
            if (f.get(1).equals("TaskName")) { header.clear(); header.addAll(f); continue; }
            if (header.isEmpty()) continue;
            var type = col(f, header, "Schedule Type") + " " + col(f, header, "Scheduled Task State");
            var name = f.get(1);
            if (!type.toLowerCase().contains("logon") || name.startsWith("\\Microsoft\\Windows\\")) continue;
            out.add(new StartupEntry("task", name.substring(name.lastIndexOf('\\') + 1), col(f, header, "Task To Run"), name, !col(f, header, "Scheduled Task State").equalsIgnoreCase("Disabled")));
        }
        return out;
    }

    static String col(List<String> row, List<String> header, String name) { var i = header.indexOf(name); return i >= 0 && i < row.size() ? row.get(i) : ""; }

    static List<String> csv(String line) {
        var out = new ArrayList<String>();
        var cur = new StringBuilder();
        var quoted = false;
        for (var i = 0; i < line.length(); i++) {
            var c = line.charAt(i);
            if (c == '"') { if (quoted && i + 1 < line.length() && line.charAt(i + 1) == '"') { cur.append('"'); i++; } else quoted = !quoted; }
            else if (c == ',' && !quoted) { out.add(cur.toString()); cur.setLength(0); }
            else cur.append(c);
        }
        out.add(cur.toString());
        return out;
    }

    /// Automatic services that are not Windows' own.
    static List<StartupEntry> services() {
        var ps = "Get-CimInstance Win32_Service | Where-Object { $_.StartMode -eq 'Auto' -and $_.PathName -notmatch '(?i)\\\\Windows\\\\' } | Select-Object Name,PathName | ConvertTo-Json -Compress";
        var text = Cmd.run("powershell", "-NoProfile", "-Command", ps).text().strip();
        var out = new ArrayList<StartupEntry>();
        if (text.isEmpty()) return out;
        try {
            var v = Json.parse(text.startsWith("[") ? text : "[" + text + "]");
            for (var o : (List<?>) v) { var m = (Map<?, ?>) o; out.add(new StartupEntry("service", (String) m.get("Name"), String.valueOf(m.get("PathName")), "services", true)); }
        } catch (RuntimeException ignored) { }
        return out;
    }
}
