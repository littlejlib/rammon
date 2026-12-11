package littlejlib.rammon.startup;

import java.io.IOException;
import java.nio.file.*;

/// Disables and re-enables one entry. Reversible: the entry goes on the disabled list first, with what is needed to put it back.
/// Anything that needs admin is never attempted; the exact command is returned instead.
public final class StartupChange {

    final StartupList list = new StartupList();

    public static String adminCommand(StartupEntry e) {
        return switch (e.kind()) {
            case "run-machine" -> "reg delete \"" + e.where() + "\" /v \"" + e.name() + "\" /f";
            case "service" -> "sc config \"" + e.name() + "\" start= demand";
            case "task" -> "schtasks /change /tn \"" + e.where() + "\" /disable";
            default -> "move \"" + e.command() + "\" to a folder outside Startup";
        };
    }

    public String disable(StartupEntry e, boolean dryRun) throws IOException {
        if (e.admin()) return "needs admin, run in an elevated terminal: " + adminCommand(e);
        if (!e.enabled()) return e.name() + " is already disabled";
        if (dryRun) return "would disable " + e.name() + " (" + e.kind() + "); put back with: rammon startup enable \"" + e.name() + "\"";
        var all = list.read();
        all.add(e);
        list.write(all);
        var ok = act(e, true);
        if (!ok) { all.remove(e); list.write(all); return "could not disable " + e.name() + " (access denied: needs admin?): " + adminCommand(e); }
        return "disabled " + e.name() + "; put back with: rammon startup enable \"" + e.name() + "\"";
    }

    public String enable(StartupEntry e, boolean dryRun) throws IOException {
        if (dryRun) return "would enable " + e.name();
        if (!act(e, false)) return "could not enable " + e.name();
        var all = list.read();
        all.remove(e);
        list.write(all);
        return "enabled " + e.name();
    }

    boolean act(StartupEntry e, boolean off) throws IOException {
        return switch (e.kind()) {
            case "run-user" -> (off ? Cmd.run("reg", "delete", e.where(), "/v", e.name(), "/f")
                : Cmd.run("reg", "add", e.where(), "/v", e.name(), "/t", "REG_SZ", "/d", e.command().replace("\"", "\\\""), "/f")).exit() == 0;
            case "folder-user" -> move(off ? Path.of(e.command()) : list.parking.resolve(e.name()), off ? list.parking.resolve(e.name()) : Path.of(e.command()));
            case "task" -> Cmd.run("schtasks", "/change", "/tn", e.where(), off ? "/disable" : "/enable").exit() == 0;
            default -> false;
        };
    }

    boolean move(Path from, Path to) throws IOException {
        if (!Files.exists(from)) return false;
        Files.createDirectories(to.getParent());
        Files.move(from, to, StandardCopyOption.REPLACE_EXISTING);
        return true;
    }
}
