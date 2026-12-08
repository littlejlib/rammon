package littlejlib.rammon.cli;

import littlejlib.rammon.journal.ProcessInfo;

import java.util.*;
import java.util.stream.Collectors;

import static littlejlib.rammon.cli.Json.*;

public final class Top {

    public static String run(List<ProcessInfo> processes, int limit, boolean json) {
        var rows = Apps.group(processes).entrySet().stream()
            .sorted(Comparator.comparingLong((Map.Entry<String, List<ProcessInfo>> e) -> Apps.inRam(e.getValue())).reversed())
            .limit(limit).toList();
        if (json) return Json.of(rows.stream().map(e -> map("app", e.getKey(), "processes", e.getValue().size(),
            "inRamMB", mb(Apps.inRam(e.getValue())), "committedMB", mb(Apps.committed(e.getValue())))).toList());
        return rows.stream().map(e -> String.format("%-28s %9d %12d %5d", e.getKey(), mb(Apps.inRam(e.getValue())),
                mb(Apps.committed(e.getValue())), e.getValue().size()))
            .collect(Collectors.joining("\n", String.format("%-28s %9s %12s %5s%n", "APP", "IN_RAM_MB", "COMMITTED_MB", "PROCS"),
                "\nFree an app's RAM: rammon trim <APP> --dry-run"));
    }
}
