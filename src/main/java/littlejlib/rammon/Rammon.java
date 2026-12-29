package littlejlib.rammon;

import jarrunner.jr.apputils.*;
import littlejlib.rammon.cli.*;
import littlejlib.rammon.fx.Commands;
import littlejlib.rammon.fx.RammonFx;
import littlejlib.rammon.journal.Journal;
import littlejlib.rammon.journal.TooHot;
import littlejlib.rammon.journal.win.*;
import littlejlib.rammon.run.RunCmd;
import littlejlib.rammon.win.*;
import littlejlib.rammon.web.MapServer;
import littlejlib.rammon.picture.win.WinRamPicture;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.*;

public final class Rammon {

    public static void main(String[] args) throws ReflectiveOperationException {
        var code = System.getProperty("os.name").startsWith("Mac") ? mac(args) : run(args);
        if (code != 0) System.exit(code);
    }

    /// By a name read at run time, so that the Windows native image never sees the Mac side and its AWT.
    static int mac(String[] args) throws ReflectiveOperationException {
        var main = Class.forName(System.getProperty("rammon.mac", "littlejlib.rammon.mac.MacMain"));
        return (int) main.getMethod("run", String[].class).invoke(null, (Object) args);
    }

    /// The exit code. The native library calls this: System.exit there would end the host process.
    public static int run(String[] args) {
        if (!System.getProperty("os.name").startsWith("Windows")) return fail("rammon runs on Windows only, for now");
        var rest = new ArrayList<>(Arrays.asList(args));
        try {
            if (!rest.isEmpty() && rest.getFirst().equals("run")) return RunCmd.run(rest.subList(1, rest.size()), TooHot.GPU, TooHot.CPU, WinTemps::read, WinJob::new);
            if (rest.contains("--help") || rest.contains("-h")) return help();
            var json = rest.remove("--json");
            var verb = rest.isEmpty() ? "" : rest.removeFirst();
            switch (verb) {
                case "" -> { return tray(); }
                case "test-alert", "test-pressure", "self-test", "show" -> Commands.send(verb);
                case "window" -> Commands.send(rest.isEmpty() ? "all" : "focus " + String.join(" ", rest));
                case "all", "apps", "focus", "app" -> {
                    var top = number(rest, "--top", number(rest, "--limit", -1));
                    try (var probe = new littlejlib.rammon.pc.win.WinPcProbe()) { return littlejlib.rammon.cli.PcCmd.run(verb, rest, top, json, () -> probe.read(1000)); }
                }
                case "audio" -> System.out.println(new WinAudioProbe().active() ? "sound is playing or recording" : "no sound active");
                case "help" -> { return help(); }
                case "stats" -> System.out.println(stats(json));
                case "top" -> {
                    var limit = number(rest, "--limit", 10);
                    if (!rest.isEmpty()) limit = Integer.parseInt(rest.removeFirst());
                    System.out.println(Top.run(new WinProcessProbe().snapshot(), limit, json));
                }
                case "cpu" -> {
                    var seconds = Math.max(1, number(rest, "--seconds", 3));
                    var limit = number(rest, "--limit", 10);
                    var probe = new WinCpuProbe();
                    var first = probe.read();
                    Thread.sleep(seconds * 1000L);
                    System.out.println(Cpu.run(littlejlib.rammon.journal.CpuUse.between(first, probe.read()), limit, json));
                }
                case "gpu" -> {
                    var seconds = Math.max(1, number(rest, "--seconds", 3));
                    var limit = number(rest, "--limit", 10);
                    System.out.println(Gpu.run(new WinGpuProbe().read(seconds * 1000L), limit, json));
                }
                case "now" -> System.out.println(littlejlib.rammon.cli.Now.run(new WinMemoryProbe().read(), new WinSensorProbe().read(1000), json));
                case "sensors" -> System.out.println(littlejlib.rammon.cli.SensorsCmd.run(new WinSensorProbe().read(1000), littlejlib.rammon.journal.win.WinDiskTemp.read(), json));
                case "disk" -> { return disk(rest, json); }
                case "guests", "guest" -> { return guests(verb, rest, json); }
                case "jvm" -> {
                    try {
                    var ws = (java.util.function.LongUnaryOperator) pid -> new WinProcessProbe().snapshot().stream().filter(p -> p.pid() == pid).mapToLong(littlejlib.rammon.journal.ProcessInfo::workingSet).findFirst().orElse(0);
                    if (rest.isEmpty()) System.out.println(JvmList.run(ws, json));
                    else if (rest.size() == 2 && rest.getFirst().equals("gc")) System.out.println(JvmGc.run(Long.parseLong(rest.get(1)), ws, 3, json));
                    else return fail("Use: rammon jvm   or   rammon jvm gc <pid>");
                    } catch (IllegalArgumentException | IOException e) { return fail(e.getMessage()); }
                }
                case "watch" -> {
                    try { System.out.println(Watch.run(rest, new littlejlib.rammon.journal.Watches(Journal.defaultDir()), Instant.now())); }
                    catch (IllegalArgumentException e) { return fail(e.getMessage()); }
                }
                case "leak" -> System.out.println(Leak.run(new WinMemoryProbe(), new WinPoolProbe(), Math.max(5, number(rest, "--seconds", 60)), json));
                case "pool" -> System.out.println(String.join("\n", littlejlib.rammon.journal.PoolTag.table(new WinPoolProbe().tags(), number(rest, "--top", 20))));
                case "trim" -> { return trim(rest, json); }
                case "startup" -> { return littlejlib.rammon.cli.StartupCmd.run(rest, json, journal()); }
                case "idlers" -> { return littlejlib.rammon.cli.Idlers.run(rest, json, journal(), number(rest, "--hours", 6), number(rest, "--top", 15)); }
                case "temp" -> { return littlejlib.rammon.cli.TempCmd.run(rest, json); }
                case "report" -> System.out.println(journal().report(Instant.now()));
                case "map" -> System.out.println(WinRamPicture.save(!rest.contains("--no-open")));
                case "web" -> web(!rest.contains("--no-open"));
                case "install" -> { return install(rest.contains("--startup")); }
                case "uninstall" -> {
                    quit();
                    return report(Install.uninstall("rammon"));
                }
                case "update" -> {
                    var r = rest.contains("--check") ? Updater.check() : Updater.update();
                    System.out.println(r.message());
                    if (r.ok() && !rest.contains("--check")) littlejlib.rammon.guard.Claude.repair();
                    return r.ok() ? 0 : 1;
                }
                case "claude" -> { return littlejlib.rammon.guard.Claude.run(rest); }
                case "quit" -> quit();
                case "render" -> Samples.write(Path.of(rest.getFirst()));
                default -> { return fail("Unknown command '" + verb + "'. See the commands with: rammon help"); }
            }
            return 0;
        } catch (NumberFormatException | NoSuchElementException e) {
            return fail("A number or value is missing or wrong. See the commands with: rammon help");
        } catch (Exception e) {
            e.printStackTrace();
            return 1;
        }
    }

    static int tray() throws IOException {
        var restart = false;
        try (var only = OneInstance.take()) {
            if (only == null) {
                Commands.send("show");
                return 0;
            }
            var console = System.err;
            ErrorLog.takeStandardError();
            try {
                WinProcessActions.closeOldTray();
                new littlejlib.rammon.guard.PressureGuard(new WinMemoryProbe(), new WinProcessProbe(), new WinTrimmer(), new WinAudioProbe(), Journal.defaultDir()).start();
                restart = RammonFx.run(new Journaling(journal()), new AutoTrim(new WinProcessProbe(), new WinTrimmer(), new WinAudioProbe()));
            } catch (Throwable t) {
                t.printStackTrace();
                StartTrouble.tell(console, t, ErrorLog.file());
                return 1;
            }
        }
        if (restart) new ProcessBuilder(JrApp.exe().orElseThrow().toString()).start();
        return 0;
    }

    static void quit() {
        Commands.send("quit");
        WinProcessActions.closeOldTray();
    }

    /// Serves the live map until no page has asked for it for a while. The address carries a secret: print it, never log it.
    static void web(boolean open) throws InterruptedException {
        var server = new MapServer(WinRamPicture::snapshot);
        System.out.println(server.address());
        System.out.flush();
        if (open) WinProcessActions.open(server.address().toString());
        server.awaitIdle(Duration.ofMinutes(5));
    }


    /// `rammon guests` (every guest) and `rammon guest <name>`; `--every SECONDS [--minutes N]` repeats it as a watch that ends by itself.
    static int guests(String verb, List<String> rest, boolean json) throws InterruptedException {
        var every = number(rest, "--every", 0);
        var minutes = number(rest, "--minutes", 10);
        if (verb.equals("guest") && rest.size() != 1) return fail("Name one guest: rammon guest <name> [--json]. See the names with: rammon guests");
        var store = Journal.defaultDir().resolve("guests");
        var wslconfig = Path.of(System.getProperty("user.home"), ".wslconfig");
        var until = Instant.now().plus(Duration.ofMinutes(minutes));
        do {
            var now = Instant.now();
            var all = littlejlib.rammon.guest.Guests.collect(littlejlib.rammon.guest.Cmd.SYSTEM, new WinProcessProbe().snapshot(), wslconfig, () -> {
                try {
                    var probe = new WinCpuProbe();
                    var first = probe.read();
                    Thread.sleep(2000);
                    return littlejlib.rammon.journal.CpuUse.between(first, probe.read());
                } catch (InterruptedException e) { Thread.currentThread().interrupt(); return null; }
            });
            all = all.stream().map(g -> { littlejlib.rammon.guest.Guests.remember(store, g, now); return g; }).toList();
            var shown = all;
            if (verb.equals("guest")) {
                var one = littlejlib.rammon.guest.Guests.find(all, rest.getFirst());
                if (one.isEmpty()) return fail("No guest named '" + rest.getFirst() + "'. Guests: " + all.stream().map(littlejlib.rammon.guest.Guest::name).toList());
                shown = List.of(one.get());
            }
            System.out.println(json ? Json.of(verb.equals("guest") ? ((List<?>) littlejlib.rammon.guest.Guests.json(shown, store, now)).getFirst() : littlejlib.rammon.guest.Guests.json(shown, store, now))
                : littlejlib.rammon.guest.Guests.text(shown, store, now));
            if (every > 0 && Instant.now().isBefore(until)) Thread.sleep(every * 1000L);
        } while (every > 0 && Instant.now().isBefore(until));
        return 0;
    }
    /// Takes `flag value` out of the arguments.
    static int number(List<String> rest, String flag, int otherwise) {
        var i = rest.indexOf(flag);
        if (i < 0) return otherwise;
        rest.remove(i);
        return Integer.parseInt(rest.remove(i < rest.size() ? i : rest.size()));
    }

    static int trim(List<String> rest, boolean json) throws IOException, InterruptedException {
        var dryRun = rest.remove("--dry-run");
        var wait = number(rest, "--wait", 10);
        if (rest.size() != 1 || rest.getFirst().startsWith("-"))
            return fail("Name exactly one app: rammon trim <app> --dry-run. See names with: rammon top");
        var outcome = Trim.run(new WinProcessProbe(), new WinTrimmer(), rest.getFirst(), dryRun, wait,
            Journal.defaultDir().resolve("never-trim.txt"), json);
        System.out.println(outcome.text());
        if (!dryRun && new WinAudioProbe().active()) System.err.println("Note: sound is playing or recording; if it stutters, that is the trim.");
        return outcome.exit();
    }

    static String stats(boolean json) {
        var s = new WinMemoryProbe().read();
        if (!json) return Display.of(s).tooltip();
        return Json.of(Json.map("percent", s.percent(), "usedBytes", s.used(), "totalBytes", s.total(), "committedBytes", s.committed(),
            "commitLimitBytes", s.commitLimit(), "pagedPoolBytes", s.pagedPool(), "nonPagedPoolBytes", s.nonPagedPool()));
    }

    /// `rammon disk scan|map|store`: the plain scan (no elevation), saved as a memory mapped file, and read from there.
    static int disk(List<String> rest, boolean json) throws IOException {
        var sub = rest.isEmpty() ? "map" : rest.removeFirst();
        var scans = new littlejlib.rammon.disk.Scans(Journal.defaultDir().resolve("disk"));
        var top = number(rest, "--top", 20);
        var depth = number(rest, "--depth", 1);
        var rescan = rest.remove("--rescan");
        if (rest.remove("--fast")) return fail("--fast (the elevated MFT helper) is not built yet; the plain scan needs no elevation and is the default");
        var path = Path.of(rest.isEmpty() ? "C:\\" : rest.getFirst());
        switch (sub) {
            case "now" -> System.out.println(DiskNow.run(new WinDiskProbe().read(Math.max(1, number(rest, "--seconds", 3)) * 1000L, journal().usedAtBoot(Instant.now())), top, json));
            case "store" -> System.out.println(Disk.store(scans));
            case "window" -> littlejlib.rammon.fx.Commands.send("focus disk.space");
            case "scan" -> {
                var file = scans.scan(path, n -> System.err.print("\r" + n + " files..."));
                System.err.println("\r" + Disk.size(java.nio.file.Files.size(file)) + " saved: " + file);
            }
            case "map" -> {
                var saved = rescan ? java.util.Optional.<littlejlib.rammon.disk.Scans.Saved>empty() : scans.covering(path);
                if (saved.isEmpty()) {
                    System.err.println("Scanning " + path + " (plain mode, no elevation) ...");
                    scans.scan(path, n -> System.err.print("\r" + n + " files..."));
                    System.err.println();
                    saved = scans.covering(path);
                }
                var all = scans.of(saved.orElseThrow().key());
                var previous = all.size() > 1 ? all.get(1).file() : null;
                System.out.println(Disk.show(all.getFirst().file(), previous, path.toAbsolutePath().normalize().toString(), top, depth, json));
            }
            default -> { return fail("Use: rammon disk map <path> | scan <path> | store"); }
        }
        return 0;
    }

    static int help() throws IOException {
        try (var in = Rammon.class.getResourceAsStream("/littlejlib-rammon-help.txt")) {
            System.out.print(new String(in.readAllBytes(), StandardCharsets.UTF_8));
        }
        return 0;
    }

    static Journal journal() {
        return new Journal(new WinMemoryProbe(), new WinProcessProbe(), new WinPoolProbe(), Journal.defaultDir()).withSensors(new WinSensorProbe());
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
