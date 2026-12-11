package littlejlib.rammon.guest;

import littlejlib.rammon.cli.Json;
import littlejlib.rammon.journal.CpuUse;
import littlejlib.rammon.journal.ProcessInfo;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.Instant;
import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static littlejlib.rammon.cli.Json.map;

/// `rammon guests` and `rammon guest <name>`: the WSL2 distros, the WSM Mac and the Android subsystem, read from outside and (when they run) inside.
/// A guest that is not running is listed as it is, never started, with the last numbers seen and their age.
public final class Guests {

    /// The VM process of each kind of guest, found in the host's process list.
    static boolean isWslVm(String p) { return p.equals("vmmem") || p.equals("vmmemwsl"); }
    static boolean isWsaVm(String p) { return p.equals("vmmemwsa") || p.equals("wsaclient") || p.equals("wsaservice"); }
    static boolean isQemu(String p) { return p.startsWith("qemu-system"); }

    static String base(String process) { var p = process.toLowerCase(); return p.endsWith(".exe") ? p.substring(0, p.length() - 4) : p; }

    public record Seen(Instant at, String text) {}

    public static List<Guest> collect(Cmd.Run cmd, List<ProcessInfo> procs, Path wslconfig, Supplier<CpuUse> cpu) {
        var names = procs.stream().map(p -> base(p.name())).collect(Collectors.toSet());
        var wslVm = names.stream().anyMatch(Guests::isWslVm);
        var qemu = names.stream().anyMatch(Guests::isQemu);
        var wsaVm = names.stream().anyMatch(Guests::isWsaVm);
        var all = new ArrayList<Guest>(Wsl.read(cmd, wslconfig));
        Wsm.read(cmd, qemu, Wsm::sshGreets).ifPresent(all::add);
        Wsa.read(cmd, wsaVm).ifPresent(all::add);
        CpuUse use = all.stream().anyMatch(Guest::running) || qemu || wsaVm ? cpu.get() : null;
        var out = new ArrayList<Guest>();
        for (var g : all) {
            java.util.function.Predicate<String> mine = g.kind().startsWith("macOS") ? Guests::isQemu : g.kind().startsWith("Android") ? Guests::isWsaVm : Guests::isWslVm;
            var vm = procs.stream().filter(p -> mine.test(base(p.name()))).toList();
            var running = !g.state().equals("stopped");
            if (!running) { out.add(g); continue; }
            if (vm.isEmpty()) { out.add(g.withHost(Guest.Host.NONE)); continue; }
            var cpuPct = use == null ? -1 : use.apps().stream().filter(a -> mine.test(base(a.name()))).mapToDouble(a -> a.cpu()).sum();
            out.add(g.withHost(new Guest.Host(true, vm.stream().mapToLong(ProcessInfo::workingSet).sum(), vm.stream().mapToLong(ProcessInfo::privateBytes).sum(),
                cpuPct, vm.stream().map(ProcessInfo::name).distinct().collect(Collectors.joining(" ")))));
        }
        return out;
    }

    // ---- the last numbers seen ----

    public static void remember(Path dir, Guest g, Instant now) {
        if (!g.running() || !g.mem().known()) return;
        try {
            Files.createDirectories(dir);
            Files.writeString(dir.resolve(g.name().replaceAll("[^A-Za-z0-9._-]", "_") + ".json"), Json.of(map("at", now.getEpochSecond(), "text", String.join("\n", body(g)))));
        } catch (IOException e) { /* a missing history is not worth failing the command */ }
    }

    public static Optional<Seen> recall(Path dir, String name) {
        try {
            var m = (Map<?, ?>) littlejlib.rammon.journal.Json.parse(Files.readString(dir.resolve(name.replaceAll("[^A-Za-z0-9._-]", "_") + ".json")));
            return Optional.of(new Seen(Instant.ofEpochSecond(((Number) m.get("at")).longValue()), (String) m.get("text")));
        } catch (IOException | RuntimeException e) { return Optional.empty(); }
    }

    // ---- text ----

    static String gb(long bytes) { return bytes < 0 ? "?" : String.format(Locale.ROOT, "%.1f", bytes / 1073741824.0); }

    static String age(Duration d) {
        return d.toMinutes() < 1 ? d.toSeconds() + " s" : d.toHours() < 1 ? d.toMinutes() + " min" : d.toDays() < 1 ? d.toHours() + " h " + d.toMinutesPart() + " min" : d.toDays() + " days";
    }

    /// The numbers of a guest that answered.
    static List<String> body(Guest g) {
        var lines = new ArrayList<String>();
        var m = g.mem();
        if (m.known()) {
            lines.add(String.format(Locale.ROOT, "memory   used %s of %s GB, cache %s, free %s%s%s", gb(m.used()), gb(m.total()), gb(m.cache()), gb(m.free()),
                m.compressed() >= 0 ? ", compressed " + gb(m.compressed()) : "", m.swapTotal() > 0 ? ", swap " + gb(m.swapUsed()) + " of " + gb(m.swapTotal()) : ""));
        }
        if (!g.pressure().isEmpty()) lines.add("pressure " + g.pressure());
        if (!g.load().isEmpty()) lines.add("load     " + g.load() + " (1, 5, 15 min)");
        if (!g.busiest().isEmpty()) lines.add("busiest  " + g.busiest().stream().map(p -> String.format(Locale.ROOT, "%s %.0f%%%s", p.name(), p.cpu(),
            p.rss() < 0 ? "" : " " + Math.round(p.rss() / 1048576.0) + " MB")).collect(Collectors.joining(", ")));
        return lines;
    }

    public static String text(List<Guest> guests, Path store, Instant now) {
        if (guests.isEmpty()) return "No guests found: no WSL distro, no WSM and no Android subsystem installed.";
        var out = new StringBuilder();
        for (var g : guests) {
            out.append(String.format("%s  (%s)  %s%n", g.name(), g.kind(), g.state()));
            if (!g.settings().isEmpty()) out.append("  settings ").append(String.join(", ", g.settings())).append('\n');
            if (!g.note().isEmpty()) out.append("  ").append(g.note()).append('\n');
            body(g).forEach(l -> out.append("  ").append(l).append('\n'));
            if (!g.running()) recall(store, g.name()).ifPresent(s -> {
                out.append("  last known ").append(age(Duration.between(s.at(), now))).append(" ago:\n");
                s.text().lines().forEach(l -> out.append("    ").append(l).append('\n'));
            });
            var h = g.host();
            if (h.visible()) out.append(String.format(Locale.ROOT, "  host     %s holds %s GB in RAM, %s GB committed%s%n", h.process(), gb(h.workingSet()), gb(h.committed()),
                h.cpu() < 0 ? "" : String.format(Locale.ROOT, ", %.1f%% of the CPU", h.cpu())));
            else if (g.running() || g.state().equals("booting") || g.state().equals("unreachable")) out.append("  host     the VM process is not visible to this session (it may need admin)\n");
        }
        return out.toString().stripTrailing();
    }

    public static Object json(List<Guest> guests, Path store, Instant now) {
        return guests.stream().map(g -> {
            var m = g.mem();
            var h = g.host();
            var seen = g.running() ? Optional.<Seen>empty() : recall(store, g.name());
            return map("name", g.name(), "kind", g.kind(), "state", g.state(), "settings", g.settings(), "note", g.note(),
                "memory", m.known() ? map("totalBytes", m.total(), "usedBytes", m.used(), "freeBytes", m.free(), "cacheBytes", m.cache(), "compressedBytes", m.compressed(),
                    "swapUsedBytes", m.swapUsed(), "swapTotalBytes", m.swapTotal()) : null,
                "pressure", g.pressure(), "load", g.load(),
                "busiest", g.busiest().stream().map(p -> map("name", p.name(), "cpuPercent", Math.round(p.cpu() * 10) / 10.0, "rssBytes", p.rss())).toList(),
                "host", h.visible() ? map("process", h.process(), "workingSetBytes", h.workingSet(), "committedBytes", h.committed(), "cpuPercentOfMachine", Math.round(h.cpu() * 10) / 10.0) : null,
                "lastKnown", seen.map(s -> map("ageSeconds", Duration.between(s.at(), now).toSeconds(), "text", s.text())).orElse(null));
        }).toList();
    }

    /// Picks one guest by name (or by what it is: mac, android, linux).
    public static Optional<Guest> find(List<Guest> guests, String name) {
        var n = name.toLowerCase();
        var alias = switch (n) { case "mac", "macos" -> "wsm"; case "android" -> "wsa"; default -> n; };
        return guests.stream().filter(g -> g.name().equalsIgnoreCase(alias)).findFirst();
    }

    private Guests() {}
}
