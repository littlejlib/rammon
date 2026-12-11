package littlejlib.rammon.cli;

import littlejlib.rammon.cleanup.ActionLog;
import littlejlib.rammon.journal.*;
import littlejlib.rammon.journal.win.WinProcessProbe;
import littlejlib.rammon.startup.*;
import littlejlib.rammon.win.*;

import java.time.*;
import java.util.*;
import java.util.stream.*;

import static littlejlib.rammon.cli.Json.*;

/// `rammon idlers [--hours N] [--top N] [--json]`: apps that sit in RAM and were never among the busy ones in the journal for N hours (default 6),
/// ranked by RAM held times hours idle. The journal keeps no window or sound history, so the foreground app is left out and sound playing now is flagged.
public final class Idlers {

    record Idle(String app, long ram, double hours, int processes) {}

    static final Set<String> SYSTEM = Set.of("system", "registry", "svchost", "csrss", "lsass", "services", "wininit", "winlogon", "dwm", "smss",
        "memcompression", "fontdrvhost", "conhost", "sihost", "explorer", "msmpeng", "securityhealthservice", "audiodg", "searchindexer", "rammon");

    /// For each app, the hours it has sat in the samples without being busy, ending at the last sample; sensor-less samples are skipped.
    static List<Idle> find(List<Sample> samples, double minHours) {
        var start = new HashMap<String, Instant>();
        var last = samples.isEmpty() ? null : samples.getLast();
        for (var s : samples) {
            if (!s.sensors().known()) continue;
            var busy = s.sensors().busy().stream().map(a -> Apps.name(a.name())).collect(Collectors.toSet());
            var here = s.apps().stream().map(a -> Apps.name(a.name())).collect(Collectors.toSet());
            start.keySet().removeIf(n -> !here.contains(n) || busy.contains(n));
            here.stream().filter(n -> !busy.contains(n)).forEach(n -> start.putIfAbsent(n, s.time()));
        }
        if (last == null) return List.of();
        return last.apps().stream().filter(a -> start.containsKey(Apps.name(a.name())) && !SYSTEM.contains(Apps.name(a.name())))
            .map(a -> new Idle(Apps.name(a.name()), a.privateBytes(), Duration.between(start.get(Apps.name(a.name())), last.time()).toMinutes() / 60.0, a.count()))
            .filter(i -> i.hours() >= minHours).sorted(Comparator.comparingDouble((Idle i) -> i.ram() * i.hours()).reversed()).toList();
    }

    /// Without sensor history: apps up for at least minHours, present in every sample of that span, and under 0.5% CPU in a live reading.
    static List<Idle> live(List<Sample> samples, double minHours, Map<String, Double> cpuNow) {
        if (samples.isEmpty()) return List.of();
        var last = samples.getLast();
        var span = samples.stream().filter(s -> Duration.between(s.time(), last.time()).toMinutes() <= minHours * 60).toList();
        return last.apps().stream().filter(a -> !SYSTEM.contains(Apps.name(a.name())) && cpuNow.getOrDefault(Apps.name(a.name()), 0.0) < 0.5
                && span.stream().allMatch(s -> s.apps().stream().anyMatch(b -> b.name().equals(a.name()))))
            .map(a -> new Idle(Apps.name(a.name()), a.privateBytes(), Duration.between(a.started(), Instant.now()).toMinutes() / 60.0, a.count()))
            .filter(i -> i.hours() >= minHours).sorted(Comparator.comparingDouble((Idle i) -> i.ram() * i.hours()).reversed()).toList();
    }

    static Map<String, Double> liveCpu() {
        try {
            var probe = new littlejlib.rammon.journal.win.WinCpuProbe();
            var first = probe.read();
            Thread.sleep(5000);
            return CpuUse.between(first, probe.read()).apps().stream().collect(Collectors.toMap(a -> Apps.name(a.name()), AppCpu::cpu, Double::sum));
        } catch (InterruptedException e) { return Map.of(); }
    }

    static String advice(Idle i, Map<String, StartupEntry> atLogon) {
        var e = atLogon.get(i.app());
        if (e != null && e.enabled() && !e.admin()) return "do not start at logon: rammon startup disable \"" + e.name() + "\"";
        if (e != null) return "starts at logon (" + e.kind() + (e.admin() ? ", needs admin" : "") + "); close it, or trim: rammon trim " + i.app();
        return i.hours() >= 24 ? "close it, or trim: rammon trim " + i.app() : "trim: rammon trim " + i.app();
    }

    public static int run(List<String> args, boolean json, Journal journal, int hours, int top) {
        var samples = journal.samples(Duration.ofDays(7), Instant.now());
        var front = new WinTrimmer().foregroundPid();
        var frontApp = new WinProcessProbe().snapshot().stream().filter(p -> p.pid() == front).map(Apps::name).findFirst().orElse("");
        var atLogon = new HashMap<String, StartupEntry>();
        StartupScan.all().forEach(e -> atLogon.putIfAbsent(e.app(), e));
        var withSensors = samples.stream().filter(s -> s.sensors().known()).toList();
        var history = withSensors.size() >= 2 && Duration.between(withSensors.getFirst().time(), withSensors.getLast().time()).toHours() >= hours;
        var found = (history ? find(samples, hours) : live(samples, hours, liveCpu())).stream().filter(i -> !i.app().equals(frontApp)).limit(top).toList();
        var basis = history ? "journal" : "live";
        var sound = new WinAudioProbe().active();
        ActionLog.add("idlers found " + found.size() + " over " + hours + " h");
        if (json) {
            System.out.println(Json.of(map("hours", hours, "basis", basis, "soundNow", sound, "idlers", found.stream().map(i -> map("app", i.app(), "ramMB", mb(i.ram()),
                "idleHours", Math.round(i.hours() * 10) / 10.0, "processes", i.processes(), "suggestion", advice(i, atLogon))).toList())));
            return 0;
        }
        if (!history) System.out.println("No CPU history in the journal for " + hours + " h yet: using a live 5 s CPU reading and each app's uptime (column: up).");
        if (found.isEmpty()) System.out.println("No app was idle for " + hours + " hours in the journal (" + samples.size() + " samples over the last 7 days).");
        found.forEach(i -> System.out.printf("%-22s %6d MB  %s %5.1f h  %s%n", i.app(), mb(i.ram()), history ? "idle" : "up  ", i.hours(), advice(i, atLogon)));
        if (sound) System.out.println("Sound is playing or recording now: an app listed above may be the one making it.");
        return 0;
    }
}
