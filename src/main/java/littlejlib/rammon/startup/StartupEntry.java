package littlejlib.rammon.startup;

import java.util.Locale;

/// One thing that starts at logon. `kind` is run-user, run-machine, folder-user, task or service; `where` is the key, folder or task path.
public record StartupEntry(String kind, String name, String command, String where, boolean enabled) {

    /// Needs admin to change: machine-wide keys, system tasks and services.
    public boolean admin() { return kind.equals("run-machine") || kind.equals("service") || kind.equals("folder-machine") || (kind.equals("task") && where.startsWith("\\Microsoft\\")); }

    /// The program's file name without .exe, from the command line; used to find it among the running apps.
    public String app() {
        var c = command.strip();
        var exe = c.startsWith("\"") ? c.substring(1, Math.max(1, c.indexOf('"', 1) < 0 ? c.length() : c.indexOf('"', 1))) : c.split("\\s+(?=-|/)")[0];
        var file = exe.substring(Math.max(exe.lastIndexOf('\\'), exe.lastIndexOf('/')) + 1).toLowerCase(Locale.ROOT);
        return file.endsWith(".exe") ? file.substring(0, file.length() - 4) : file;
    }
}
