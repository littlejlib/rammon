package littlejlib.rammon.picture;

import littlejlib.rammon.journal.ProcessInfo;

import java.util.List;
import java.util.Map;
import java.util.function.Function;

import static littlejlib.rammon.picture.Kind.*;

/** The whole of a Mac's RAM as a tree; what no figure explains gets its own block. */
public final class MacBreakdown {

    public static Node of(long total, long wired, long compressed, long fileBacked, long purgeable, long free,
                          List<ProcessInfo> processes, Function<ProcessInfo, String> role, Map<Long, String> sessions) {
        var apps = Apps.group(processes.stream().filter(p -> p.pid() != 0).toList(), role, sessions);
        var system = Node.group("macOS", WINDOWS, "in no app list", List.of(
            Node.leaf("Wired, cannot move", wired, WINDOWS, "kernel and drivers"),
            Node.leaf("Compressed memory", compressed, WINDOWS, "app memory squeezed")));
        var cache = fileBacked + purgeable;
        var rest = total - apps.bytes() - system.bytes() - cache - free;
        return Node.group("Installed RAM", ALL, "", List.of(apps, system,
            Node.leaf("Shared and unaccounted", rest, SHARED, "memory shared between apps, graphics, other users' processes"),
            Node.leaf("Cached files", cache, CACHE, "given up when apps need it"),
            Node.leaf("Free", free, FREE, "")));
    }
}
