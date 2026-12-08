package littlejlib.rammon.cli;

import littlejlib.rammon.Trimmer;
import littlejlib.rammon.journal.*;

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.stream.Collectors;

import static littlejlib.rammon.cli.Json.*;

public final class Trim {

    public record Outcome(int exit, String text) {}

    static Set<String> never(Path file) throws IOException {
        if (!Files.exists(file)) return Set.of();
        return Files.readAllLines(file).stream().map(String::strip).filter(l -> !l.isEmpty() && !l.startsWith("#"))
            .map(Apps::name).collect(Collectors.toSet());
    }

    static long inRam(ProcessProbe probe, Set<Long> pids) {
        return Apps.inRam(probe.snapshot().stream().filter(p -> pids.contains(p.pid())).toList());
    }

    /// The app's processes and what they started.
    public static Set<Long> pids(List<ProcessInfo> all, String app) {
        return TrimPlan.tree(all, Apps.name(app)).stream().map(ProcessInfo::pid).collect(Collectors.toSet());
    }

    public static Outcome run(ProcessProbe probe, Trimmer trimmer, String app, boolean dryRun, int wait, Path neverFile, boolean json)
            throws IOException, InterruptedException {
        var name = Apps.name(app);
        var plan = TrimPlan.of(probe.snapshot(), name, trimmer.foregroundPid(), ProcessHandle.current().pid(), never(neverFile));
        if (plan.chosen().isEmpty() && plan.skipped().isEmpty())
            return new Outcome(3, "No running app named '" + name + "'. See names with: rammon top 30");
        var pids = plan.chosen().stream().map(ProcessInfo::pid).collect(Collectors.toSet());
        var before = Apps.inRam(plan.chosen());
        var trimmed = 0;
        long after = before, later = before;
        if (!dryRun && !pids.isEmpty()) {
            for (var pid : pids) if (trimmer.trim(pid)) trimmed++;
            Thread.sleep(2000);
            after = inRam(probe, pids);
            Thread.sleep(wait * 1000L);
            later = inRam(probe, pids);
        }
        var reasons = plan.skipped().values().stream().collect(Collectors.groupingBy(r -> r, LinkedHashMap::new, Collectors.counting()));
        var exit = pids.isEmpty() || !dryRun && trimmed == 0 ? 4 : 0;
        if (json) return new Outcome(exit, Json.of(map("app", name, "dryRun", dryRun, "chosen", pids.size(), "trimmed", trimmed,
            "refusedByWindows", dryRun ? 0 : pids.size() - trimmed, "skipped", reasons, "inRamBeforeMB", mb(before),
            "inRamAfterMB", mb(after), "inRamLaterMB", mb(later), "laterSeconds", wait)));
        var out = new StringBuilder();
        if (dryRun) out.append("Dry run: would trim " + pids.size() + " process(es) of " + name + ", holding " + mb(before) + " MB. Nothing changed.");
        else if (pids.isEmpty()) out.append("Nothing trimmed in " + name + ".");
        else out.append("Trimmed " + trimmed + " of " + pids.size() + " process(es) of " + name + ".\nIn RAM: " + mb(before) + " MB before, "
            + mb(after) + " MB after, " + mb(later) + " MB " + wait + " s later.");
        reasons.forEach((reason, count) -> out.append("\nLeft alone: " + count + " (" + reason + ")"));
        return new Outcome(exit, out.toString());
    }
}
