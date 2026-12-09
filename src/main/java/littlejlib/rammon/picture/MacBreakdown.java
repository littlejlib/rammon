package littlejlib.rammon.picture;

import littlejlib.rammon.journal.ProcessInfo;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static littlejlib.rammon.picture.Kind.*;

/** The whole of a Mac's RAM as a tree; what no figure explains gets its own block. */
public final class MacBreakdown {

    public static Node of(long total, long appMemory, long wired, long compressed, long fileBacked, long purgeable, long free,
                          List<ProcessInfo> processes, Function<ProcessInfo, String> role, Map<Long, String> sessions) {
        var apps = Apps.group(within(processes.stream().filter(p -> p.pid() != 0).toList(), appMemory), role, sessions);
        var system = Node.group("macOS", WINDOWS, "in no app list", List.of(
            Node.leaf("Wired, cannot move", wired, WINDOWS, "kernel and drivers"),
            Node.leaf("Compressed memory", compressed, WINDOWS, "app memory squeezed")));
        var cache = fileBacked + purgeable;
        var rest = total - apps.bytes() - system.bytes() - cache - free;
        return Node.group("Installed RAM", ALL, "", List.of(apps, system,
            Node.leaf("Shared and unaccounted", rest, SHARED, "graphics and what no figure explains"),
            Node.leaf("Cached files", cache, CACHE, "given up when apps need it"),
            Node.leaf("Free", free, FREE, "")));
    }

    /**
     * A process's resident figure also counts pages that are shared or backed by files, which have blocks of their own.
     * So the apps together are scaled down to the app memory macOS reports, keeping their proportions.
     */
    static List<ProcessInfo> within(List<ProcessInfo> processes, long appMemory) {
        var sum = processes.stream().mapToLong(ProcessInfo::privateWorkingSet).sum();
        if (sum <= appMemory) return processes;
        var share = (double) appMemory / sum;
        return processes.stream().map(p -> new ProcessInfo(p.pid(), p.parentPid(), p.name(), p.privateBytes(), p.workingSet(),
            (long) (p.privateWorkingSet() * share), p.handles(), p.started())).toList();
    }
}
