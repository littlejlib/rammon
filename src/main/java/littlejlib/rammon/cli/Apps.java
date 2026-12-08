package littlejlib.rammon.cli;

import littlejlib.rammon.journal.ProcessInfo;

import java.util.*;
import java.util.stream.Collectors;

/// An app is every process with one name, `.exe` and letter case aside.
final class Apps {

    static String name(ProcessInfo p) { return name(p.name()); }

    static String name(String exe) {
        var n = exe.toLowerCase(Locale.ROOT);
        return n.endsWith(".exe") ? n.substring(0, n.length() - 4) : n;
    }

    static Map<String, List<ProcessInfo>> group(List<ProcessInfo> all) {
        return all.stream().filter(p -> p.pid() != 0 && !p.name().isEmpty()).collect(Collectors.groupingBy(Apps::name));
    }

    static long inRam(List<ProcessInfo> ps) { return ps.stream().mapToLong(ProcessInfo::privateWorkingSet).sum(); }

    static long committed(List<ProcessInfo> ps) { return ps.stream().mapToLong(ProcessInfo::privateBytes).sum(); }
}
