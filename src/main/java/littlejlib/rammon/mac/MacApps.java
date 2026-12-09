package littlejlib.rammon.mac;

import java.util.*;

/// Quitting or restarting the app that holds the memory. Always the polite way: the app may ask to save,
/// and one that stays open is left running.
final class MacApps {

    record App(String name, String bundle, long bytes) {}

    static final Set<String> NOT_OFFERED = Set.of("Finder", "Dock", "rammon");

    /// Apps that run from a .app, leaving out the system's own background parts; largest first.
    static List<App> list() {
        var processes = new MacProcesses();
        var found = new HashMap<String, App>();
        for (var p : processes.snapshot()) {
            var bundle = MacProcesses.bundle(processes.paths.get(p.pid()));
            if (bundle == null || processes.paths.get(p.pid()).contains(".appex/") || bundle.startsWith("/System/Library/") || bundle.startsWith("/Library/") || NOT_OFFERED.contains(p.name())) continue;
            found.merge(p.name(), new App(p.name(), bundle, p.privateBytes()), (a, b) -> new App(a.name(), a.bundle(), a.bytes() + b.bytes()));
        }
        return found.values().stream().sorted(Comparator.comparingLong(App::bytes).reversed()).toList();
    }

    static Optional<App> find(String name) {
        return list().stream().filter(a -> a.name().equalsIgnoreCase(name)).findFirst();
    }

    /// True when every process of the app has gone within the wait.
    static boolean quit(App app) throws InterruptedException {
        Sh.run("osascript", "-e", "on run argv", "-e", "tell application (item 1 of argv) to quit", "-e", "end run", app.bundle());
        for (var i = 0; i < 30; i++) {
            if (find(app.name()).isEmpty()) return true;
            Thread.sleep(1000);
        }
        return false;
    }

    static String act(App app, boolean restart) throws InterruptedException {
        if (!quit(app)) return app.name() + " is still running; it may be waiting for you to save something. Nothing was forced.";
        if (!restart) return app.name() + " was quit.";
        return Sh.run("open", app.bundle()).exit() == 0 ? app.name() + " was restarted." : app.name() + " was quit but did not reopen.";
    }
}
