package littlejlib.rammon.picture;

import littlejlib.rammon.journal.ProcessInfo;

import java.util.*;
import java.util.stream.Collectors;

import static littlejlib.rammon.picture.Kind.APPS;

/**
 * Claude Code sessions by their own names, each with everything it started. Names are private: they are only for a
 * live page on this computer, never for a file.
 */
final class Sessions {

    static final String APP = "claude";

    /** Process ids of each session's whole tree; a session started by another session is its own. */
    static Map<Long, List<ProcessInfo>> trees(List<ProcessInfo> processes, Map<Long, String> names) {
        var byPid = processes.stream().collect(Collectors.toMap(ProcessInfo::pid, p -> p, (a, b) -> a));
        var trees = new LinkedHashMap<Long, List<ProcessInfo>>();
        for (var p : processes) {
            var root = sessionOf(p, byPid, names);
            if (root != null) trees.computeIfAbsent(root, r -> new ArrayList<>()).add(p);
        }
        return trees;
    }

    static Long sessionOf(ProcessInfo p, Map<Long, ProcessInfo> byPid, Map<Long, String> names) {
        var current = p;
        for (var depth = 0; depth < 32; depth++) {
            if (names.containsKey(current.pid()) && current.name().equalsIgnoreCase(APP + ".exe")) return current.pid();
            var parent = byPid.get(current.parentPid());
            if (parent == null || parent.pid() == 0 || parent.started().isAfter(current.started())) return null;
            current = parent;
        }
        return null;
    }

    static List<Node> nodes(Map<Long, List<ProcessInfo>> trees, Map<Long, String> names) {
        var used = new HashSet<String>();
        return trees.entrySet().stream().map(e -> {
            var label = names.get(e.getKey());
            if (!used.add(label)) label = label + " (" + e.getKey() + ")";
            return session(label, e.getKey(), e.getValue());
        }).toList();
    }

    static Node session(String label, long pid, List<ProcessInfo> tree) {
        if (tree.size() == 1) return Node.leaf(label, tree.getFirst().privateWorkingSet(), APPS, "1 process");
        var parts = tree.stream().collect(Collectors.groupingBy(
            p -> p.pid() == pid ? "Claude Code itself" : "started: " + p.name().replaceFirst("(?i)\\.exe$", ""),
            Collectors.summingLong(ProcessInfo::privateWorkingSet)));
        return Node.group(label, APPS, tree.size() + " processes",
            parts.entrySet().stream().map(e -> Node.leaf(e.getKey(), e.getValue(), APPS, "")).toList());
    }
}
