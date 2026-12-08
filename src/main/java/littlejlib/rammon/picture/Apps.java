package littlejlib.rammon.picture;

import littlejlib.rammon.journal.ProcessInfo;

import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

import static littlejlib.rammon.picture.Kind.APPS;

/** Processes grouped under the app that owns them, then by their role in it. */
final class Apps {

    static final long SMALL = 40L << 20;
    static final Set<String> HOSTED = Set.of("msedgewebview2.exe", "conhost.exe");

    static Node group(List<ProcessInfo> all, Function<ProcessInfo, String> role, Map<Long, String> sessions) {
        var trees = Sessions.trees(all, sessions);
        var inSessions = trees.values().stream().flatMap(List::stream).map(ProcessInfo::pid).collect(Collectors.toSet());
        var processes = all.stream().filter(p -> !inSessions.contains(p.pid())).toList();
        var byPid = processes.stream().collect(Collectors.toMap(ProcessInfo::pid, p -> p, (a, b) -> a));
        var apps = processes.stream().collect(Collectors.groupingBy(p -> owner(p, byPid).name()));
        var nodes = new ArrayList<Node>();
        var small = new ArrayList<Node>();
        apps.forEach((name, members) -> {
            var app = app(name, members, role);
            (app.bytes() < SMALL ? small : nodes).add(app);
        });
        if (!trees.isEmpty()) {
            var claude = new ArrayList<>(Sessions.nodes(trees, sessions));
            nodes.removeIf(n -> {
                if (!n.label().equals(Sessions.APP)) return false;
                claude.add(Node.leaf("other claude processes", n.bytes(), APPS, n.note()));
                return true;
            });
            nodes.add(Node.group(Sessions.APP, APPS, trees.size() + " sessions", claude));
        }
        if (!small.isEmpty()) nodes.add(Node.group(small.size() + " small apps", APPS,
            "each under " + (SMALL >> 20) + " MB", small));
        return Node.group("Apps", APPS, "memory each app holds for itself", nodes);
    }

    /** Up through processes of the same name, and from a hosted helper to its host. A parent younger than its child is a reused pid. */
    static ProcessInfo owner(ProcessInfo p, Map<Long, ProcessInfo> byPid) {
        var current = p;
        for (var depth = 0; depth < 16; depth++) {
            var parent = byPid.get(current.parentPid());
            if (parent == null || parent.pid() == 0 || parent.started().isAfter(current.started())) break;
            if (!parent.name().equalsIgnoreCase(current.name()) && !HOSTED.contains(current.name().toLowerCase())) break;
            current = parent;
        }
        return current;
    }

    static Node app(String name, List<ProcessInfo> members, Function<ProcessInfo, String> role) {
        var label = name.endsWith(".exe") ? name.substring(0, name.length() - 4) : name;
        var note = members.size() == 1 ? "1 process" : members.size() + " processes";
        var parts = members.stream().collect(Collectors.groupingBy(role,
            Collectors.summarizingLong(ProcessInfo::privateWorkingSet)));
        if (parts.size() < 2) return Node.leaf(label, members.stream().mapToLong(ProcessInfo::privateWorkingSet).sum(), APPS, note);
        return Node.group(label, APPS, note, parts.entrySet().stream().map(e -> Node.leaf(
            e.getValue().getCount() > 1 ? e.getKey() + " ×" + e.getValue().getCount() : e.getKey(), e.getValue().getSum(), APPS, "")).toList());
    }
}
