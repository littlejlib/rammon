package littlejlib.rammon.mac;

import jarrunner.jr.apputils.*;
import littlejlib.rammon.*;
import littlejlib.rammon.cli.*;
import littlejlib.rammon.journal.Journal;
import littlejlib.rammon.web.MapServer;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

/// rammon on macOS. Reached from the jar only, so none of it is in the Windows native library.
public final class MacMain {

    public static int run(String[] args) {
        // a menu bar app: no Dock tile
        System.setProperty("apple.awt.UIElement", "true");
        var rest = new ArrayList<>(Arrays.asList(args));
        try {
            if (rest.contains("--help") || rest.contains("-h")) return help();
            var json = rest.remove("--json");
            var yes = rest.remove("--yes");
            var verb = rest.isEmpty() ? "" : rest.removeFirst();
            switch (verb) {
                case "" -> menuBar();
                case "help" -> { return help(); }
                case "stats" -> System.out.println(stats(Vm.read(), json));
                case "top" -> System.out.println(top(rest.isEmpty() ? 10 : Integer.parseInt(rest.getLast()), json));
                case "report" -> System.out.println(journal().report(Instant.now()));
                case "sample" -> journal().tick(Instant.now()).forEach(a -> System.out.println(a.title()));
                case "map" -> {
                    var file = MacPicture.write();
                    System.out.println(file);
                    if (!rest.contains("--no-open")) MacPicture.show(file);
                }
                case "web" -> web(!rest.contains("--no-open"));
                case "close", "restart" -> { return close(rest, verb.equals("restart")); }
                case "squeeze" -> { return asked(Squeeze.WARNING, yes, Squeeze::run); }
                case "release" -> { return asked(Release.WARNING, yes, Release::run); }
                case "install" -> { return install(rest.contains("--startup")); }
                case "uninstall" -> {
                    quit();
                    return report(Install.uninstall("rammon"));
                }
                case "update" -> {
                    var r = rest.contains("--check") ? Updater.check() : Updater.update();
                    System.out.println(r.message());
                    return r.ok() ? 0 : 1;
                }
                case "quit" -> quit();
                default -> { return fail("Unknown command '" + verb + "'. See the commands with: rammon help"); }
            }
            return 0;
        } catch (NumberFormatException e) {
            return fail("A number is wrong. See the commands with: rammon help");
        } catch (Exception e) {
            e.printStackTrace();
            return 1;
        }
    }

    static Journal journal() {
        var processes = new MacProcesses();
        return new Journal(() -> Vm.read().stats(), processes, List::of, Journal.defaultDir());
    }

    static String stats(Vm m, boolean json) {
        if (json) return Json.of(Json.map("percent", m.stats().percent(), "usedBytes", m.used(), "totalBytes", m.total(),
            "wiredBytes", m.wired(), "compressedBytes", m.compressed(), "swapUsedBytes", m.swapUsed(), "pressure", m.pressure()));
        return String.format(Locale.ROOT, "RAM %d%%: %.1f of %.1f GB%nPressure %s%nCompressed %.1f GB, swap on disk %.1f GB",
            m.stats().percent(), Squeeze.gb(m.used()), Squeeze.gb(m.total()), m.pressure(), Squeeze.gb(m.compressed()), Squeeze.gb(m.swapUsed()));
    }

    static String top(int limit, boolean json) {
        var text = Top.run(new MacProcesses().snapshot(), limit, json);
        if (json) return text.replace("\"committedMB\"", "\"footprintMB\"");
        return text.replace("COMMITTED_MB", "FOOTPRINT_MB").replaceFirst("\nFree an app's RAM:.*$", "\nQuit or restart one: rammon restart <APP>");
    }

    static int close(List<String> rest, boolean restart) throws InterruptedException {
        if (rest.isEmpty()) return fail("Name the app, as in `rammon top`.");
        var name = String.join(" ", rest);
        var app = MacApps.find(name);
        if (app.isEmpty()) {
            System.err.println("No running app named '" + name + "' that rammon can quit.");
            return 3;
        }
        System.out.println(MacApps.act(app.get(), restart));
        return 0;
    }

    interface Experiment { String run() throws Exception; }

    static int asked(String warning, boolean yes, Experiment what) throws Exception {
        System.out.println(warning);
        if (!yes) return fail("\nNothing was done. Run it again with --yes to go ahead.");
        System.out.println("\n" + what.run());
        return 0;
    }

    static void web(boolean open) throws InterruptedException {
        var server = new MapServer(MacPicture::snapshot);
        System.out.println(server.address());
        System.out.flush();
        if (open) Sh.run("open", server.address().toString());
        server.awaitIdle(Duration.ofMinutes(5));
    }

    /// The map server is its own process, as on Windows.
    static void startMap() throws IOException {
        var exe = JrApp.exe();
        if (exe.isPresent()) new ProcessBuilder(exe.get().toString(), "web")
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.appendTo(ErrorLog.file())).start();
    }

    static Path pidFile() { return Journal.defaultDir().resolve("menubar.pid"); }

    static void menuBar() throws Exception {
        var restart = false;
        try (var only = OneInstance.take()) {
            if (only == null) return;
            ErrorLog.takeStandardError();
            Files.writeString(pidFile(), Long.toString(ProcessHandle.current().pid()));
            try { restart = new MacMenu().run(); }
            finally { Files.deleteIfExists(pidFile()); }
        }
        if (restart) new ProcessBuilder(JrApp.exe().orElseThrow().toString()).start();
        // AWT's threads would otherwise keep the process alive
        System.exit(0);
    }

    static void quit() throws IOException {
        if (!Files.exists(pidFile())) return;
        var running = ProcessHandle.of(Long.parseLong(Files.readString(pidFile()).strip()));
        if (running.isPresent() && running.get().info().command().orElse("").contains("rammon")) running.get().destroy();
        Files.deleteIfExists(pidFile());
    }

    static int help() throws IOException {
        try (var in = MacMain.class.getResourceAsStream("/littlejlib-rammon-help-mac.txt")) {
            System.out.print(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        return 0;
    }

    static int install(boolean startup) {
        if (JrApp.exe().isEmpty()) return fail("install runs from the rammon program, not from a jar");
        var install = Install.app("rammon").displayName("rammon").description("RAM use in the menu bar");
        var code = report((startup ? install.startAtLogin("") : install).run());
        if (code == 0) System.out.println("rammon is installed. Start the menu bar icon with: open ~/Applications/rammon.app");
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
