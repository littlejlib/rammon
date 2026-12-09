package littlejlib.rammon.picture;

import littlejlib.rammon.journal.ProcessInfo;

import java.util.*;
import java.util.stream.Collectors;

/// Processes by the app that owns them, named as the picture names it.
public final class AppGroups {

    public static Map<String, List<ProcessInfo>> of(List<ProcessInfo> processes) {
        var byPid = processes.stream().collect(Collectors.toMap(ProcessInfo::pid, p -> p, (a, b) -> a));
        return processes.stream().filter(p -> p.pid() != 0 && !p.name().equals(Breakdown.COMPRESSION))
            .collect(Collectors.groupingBy(p -> label(Apps.owner(p, byPid).name())));
    }

    static String label(String name) { return name.endsWith(".exe") ? name.substring(0, name.length() - 4) : name; }
}
