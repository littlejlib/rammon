package littlejlib.rammon;

import jarrunner.jr.apputils.*;
import littlejlib.rammon.win.*;

import java.nio.file.Path;
import java.util.Arrays;

public final class Rammon {

    static final String USAGE = "usage: rammon [install [--startup] | uninstall | update [--check] | quit | stats | render <dir>]";

    public static void main(String[] args) {
        var code = run(args);
        if (code != 0) System.exit(code);
    }

    /// The exit code. The native library calls this: System.exit there would end the host process.
    public static int run(String[] args) {
        if (!System.getProperty("os.name").startsWith("Windows")) return fail("rammon runs on Windows only, for now");
        var rest = Arrays.asList(args);
        try {
            switch (args.length == 0 ? "" : args[0]) {
                case "" -> new WinTray().run(new WinMemoryProbe());
                case "install" -> { return install(rest.contains("--startup")); }
                case "uninstall" -> {
                    WinTray.quitRunning();
                    return report(Install.uninstall("rammon"));
                }
                case "update" -> {
                    var r = rest.contains("--check") ? Updater.check() : Updater.update();
                    System.out.println(r.message());
                    return r.ok() ? 0 : 1;
                }
                case "quit" -> WinTray.quitRunning();
                case "stats" -> System.out.println(Display.of(new WinMemoryProbe().read()).tooltip());
                case "render" -> Samples.write(Path.of(args[1]));
                default -> { return fail(USAGE); }
            }
            return 0;
        } catch (Exception e) {
            e.printStackTrace();
            return 1;
        }
    }

    static int install(boolean startup) {
        if (JrApp.exe().isEmpty()) return fail("install runs from rammon.exe, not from a jar");
        var install = Install.app("rammon").displayName("rammon").description("RAM use in the tray");
        var r = (startup ? install.startAtLogin("") : install).run();
        var code = report(r);
        if (code == 0) System.out.println("rammon is installed. Run: rammon");
        return code;
    }

    static int report(Install.Result r) {
        r.problems().forEach(p -> System.err.println("rammon: " + p));
        return r.ok() ? 0 : 1;
    }

    static int fail(String message) {
        System.err.println(message);
        return 2;
    }
}
