package littlejlib.rammon.pc;

import littlejlib.rammon.journal.ProcessInfo;
import littlejlib.rammon.picture.Breakdown;

import java.time.*;
import java.util.*;

/// The apps that pass a filter, side by side with every figure, the costliest in RAM first, and their sum.
public record AppTable(List<AppRow> rows, AppRow sum, int of, List<String> unmatched, Map<String, String> near, long compressedStore) {

    /// A trim older than this is no longer worth a word: what the app uses has come back.
    public static final Duration LATELY = Duration.ofHours(1);

    public static final String EXPLAINED = "RAM is what an app holds in the memory chips now; COMMITTED is what Windows has promised it wherever it is, "
        + "so NOT IN RAM is compressed, in the page file, or never used.";

    /// `filter` null is every app. `trims` is the last trim of each process.
    public static AppTable of(Pc pc, AppFilter filter, Map<Long, Instant> trims) {
        var at = pc.at(Figures.RAM);
        var rows = pc.apps().entrySet().stream().filter(e -> filter == null || filter.matches(names(e.getKey(), e.getValue())))
            .map(e -> row(pc, e.getKey(), e.getValue(), trims))
            .sorted(Comparator.comparingDouble((AppRow r) -> r.values()[at]).reversed()).toList();
        var all = new HashSet<String>();
        pc.apps().forEach((app, ps) -> all.addAll(names(app, ps)));
        var unmatched = filter == null ? List.<String>of() : filter.unmatched(all);
        var near = new LinkedHashMap<String, String>();
        unmatched.forEach(u -> AppFilter.near(u, pc.apps().keySet()).ifPresent(n -> near.put(u, n)));
        var store = pc.read().processes().stream().filter(p -> p.name().equals(Breakdown.COMPRESSION)).mapToLong(ProcessInfo::workingSet).sum();
        return new AppTable(rows, sum(pc, rows), pc.apps().size(), unmatched, near, store);
    }

    static Set<String> names(String app, List<ProcessInfo> processes) {
        var out = new HashSet<String>();
        out.add(app);
        processes.forEach(p -> out.add(p.name()));
        return out;
    }

    static AppRow row(Pc pc, String app, List<ProcessInfo> ps, Map<Long, Instant> trims) {
        var v = pc.sum(ps);
        var now = pc.read().at();
        var oldest = ps.stream().map(ProcessInfo::started).filter(s -> s.isAfter(Instant.EPOCH)).min(Comparator.naturalOrder()).orElse(now);
        var trimmed = ps.stream().map(p -> trims.get(p.pid())).filter(t -> t != null && t.isAfter(now.minus(LATELY))).max(Comparator.naturalOrder()).orElse(null);
        return new AppRow(app, ps.size(), Math.max(0, Duration.between(oldest, now).toSeconds()), ps.stream().mapToLong(ProcessInfo::workingSet).sum(),
            Math.max(0, (long) (v[pc.at(Figures.COMMITTED)] - v[pc.at(Figures.RAM)])), v, trimmed);
    }

    /// Whole working sets are not added up: what processes share would be counted once for each.
    static AppRow sum(Pc pc, List<AppRow> rows) {
        var v = new double[pc.read().columns().size()];
        var processes = 0;
        var notInRam = 0L;
        for (var r : rows) {
            processes += r.processes();
            notInRam += r.notInRam();
            for (var i = 0; i < v.length; i++) v[i] += r.values()[i];
        }
        return new AppRow("SUM of " + rows.size(), processes, 0, 0, notInRam, v, null);
    }
}
