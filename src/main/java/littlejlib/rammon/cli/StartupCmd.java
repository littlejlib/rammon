package littlejlib.rammon.cli;

import littlejlib.rammon.cleanup.ActionLog;
import littlejlib.rammon.journal.*;
import littlejlib.rammon.startup.*;
import littlejlib.rammon.journal.win.WinProcessProbe;

import java.io.IOException;
import java.time.*;
import java.util.*;
import java.util.stream.*;

import static littlejlib.rammon.cli.Json.*;

/// `rammon startup [disable|enable <name>] [--dry-run] [--json]`: what starts at logon, what each holds in RAM and how busy it was.
public final class StartupCmd {

    record Cost(long ramBytes, int processes, double busyShare, double avgCpu) {}

    /// RAM now, and from the last week of journal samples the share of samples in which the app was among the busy ones, and its CPU then.
    static Map<String, Cost> costs(List<StartupEntry> entries, Journal journal) {
        var running = Apps.group(new WinProcessProbe().snapshot());
        var samples = journal.samples(Duration.ofDays(7), Instant.now());
        var out = new HashMap<String, Cost>();
        for (var e : entries) {
            var app = e.app();
            var ps = running.getOrDefault(app, List.of());
            var busy = samples.stream().flatMap(s -> s.sensors().busy().stream()).filter(a -> Apps.name(a.name()).equals(app)).mapToInt(AppLoad::cpu).toArray();
            out.put(e.kind() + "|" + e.name(), new Cost(Apps.inRam(ps), ps.size(), samples.isEmpty() ? 0 : busy.length / (double) samples.size(),
                busy.length == 0 ? 0 : Arrays.stream(busy).average().orElse(0) / 10));
        }
        return out;
    }

    public static int run(List<String> args, boolean json, Journal journal) throws IOException {
        var dry = args.remove("--dry-run");
        var verb = !args.isEmpty() && List.of("disable", "enable", "disabled").contains(args.getFirst()) ? args.removeFirst() : "list";
        var change = new StartupChange();
        if (verb.equals("disable") || verb.equals("enable")) {
            if (args.size() != 1) { System.err.println("Name one entry: rammon startup " + verb + " <name> [--dry-run]"); return 2; }
            var pool = verb.equals("enable") ? new StartupList().read() : StartupScan.all();
            var hits = pool.stream().filter(e -> e.name().toLowerCase().contains(args.getFirst().toLowerCase())).toList();
            if (hits.size() != 1) { System.err.println(hits.isEmpty() ? "No entry matches '" + args.getFirst() + "'." : "More than one match: " + hits.stream().map(StartupEntry::name).collect(Collectors.joining(", "))); return 2; }
            var msg = verb.equals("enable") ? change.enable(hits.getFirst(), dry) : change.disable(hits.getFirst(), dry);
            ActionLog.add("startup " + verb + " " + hits.getFirst().name() + (dry ? " (dry run)" : ""));
            System.out.println(json ? Json.of(map("result", msg)) : msg);
            return 0;
        }
        var entries = verb.equals("disabled") ? new StartupList().read() : StartupScan.all();
        var cost = costs(entries, journal);
        entries.sort(Comparator.comparingLong((StartupEntry e) -> cost.get(e.kind() + "|" + e.name()).ramBytes()).reversed());
        var rows = entries.stream().map(e -> { var c = cost.get(e.kind() + "|" + e.name());
            return map("kind", e.kind(), "name", e.name(), "command", e.command(), "where", e.where(), "enabled", e.enabled(), "needsAdmin", e.admin(),
                "ramMB", mb(c.ramBytes()), "processes", c.processes(), "busySamplesPercent", Math.round(c.busyShare() * 100), "avgCpuPercentWhenBusy", Math.round(c.avgCpu() * 10) / 10.0,
                "disableCommand", e.admin() ? StartupChange.adminCommand(e) : "rammon startup disable \"" + e.name() + "\""); }).toList();
        ActionLog.add("startup " + verb + " " + entries.size() + " entries");
        if (json) { System.out.println(Json.of(rows)); return 0; }
        System.out.printf("%-13s %-28s %7s  %s%n", "KIND", "NAME", "RAM", "NOTE");
        for (var e : entries) {
            var c = cost.get(e.kind() + "|" + e.name());
            System.out.printf("%-13s %-28s %5d MB  %s%s%n", e.kind(), trim(e.name(), 28), mb(c.ramBytes()),
                c.processes() == 0 ? "not running" : "busy in " + Math.round(c.busyShare() * 100) + "% of samples",
                !e.enabled() ? "; disabled" : e.admin() ? "; needs admin: " + StartupChange.adminCommand(e) : "; disable: rammon startup disable \"" + e.name() + "\"");
        }
        return 0;
    }

    static String trim(String s, int n) { return s.length() <= n ? s : s.substring(0, n - 1) + "~"; }
}
