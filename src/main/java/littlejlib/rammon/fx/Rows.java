package littlejlib.rammon.fx;

import javafx.scene.control.TreeItem;
import littlejlib.rammon.journal.ProcessInfo;
import littlejlib.rammon.pc.*;
import littlejlib.rammon.picture.Node;

import java.util.*;
import java.util.stream.IntStream;

/// Makes the lines of the list: every app that uses any of the figures, opening into its processes, or the folders of the place on screen.
final class Rows {

    static List<TreeItem<ListRow>> apps(Pc pc, List<String> columns, String sort, String typed, Set<String> open) {
        var at = columns.stream().mapToInt(pc::at).toArray();
        var by = pc.at(sort);
        var found = new LinkedHashMap<String, List<ProcessInfo>>();
        var sums = new HashMap<String, double[]>();
        pc.apps().forEach((app, ps) -> {
            var some = ProcessList.narrow(typed, app, ps);
            if (some.isEmpty()) return;
            var v = pc.sum(some);
            if (typed.isBlank() && Arrays.stream(at).noneMatch(i -> pc.read().columns().get(i).unit().shows(v[i]))) return;
            found.put(app, some);
            sums.put(app, v);
        });
        var most = new double[pc.read().columns().size()];
        sums.values().forEach(v -> { for (var i = 0; i < v.length; i++) most[i] = Math.max(most[i], v[i]); });
        var ram = pc.at(Figures.RAM);
        return found.keySet().stream().sorted(Comparator.comparingDouble((String a) -> sums.get(a)[by]).thenComparingDouble(a -> sums.get(a)[ram]).reversed())
            .map(app -> app(pc, app, found.get(app), sums.get(app), at, by, most, open)).toList();
    }

    static TreeItem<ListRow> app(Pc pc, String app, List<ProcessInfo> ps, double[] sum, int[] at, int by, double[] most, Set<String> open) {
        var one = ps.size() == 1;
        var item = new TreeItem<>(row(pc, app, one ? app : app + " (" + ps.size() + ")", one ? ps.getFirst().pid() : 0, sum, at, most, most[by] == 0 ? 0 : sum[by] / most[by]));
        if (one) return item;
        item.getChildren().setAll(ps.stream().sorted(Comparator.comparingDouble((ProcessInfo p) -> pc.values(p.pid())[by]).reversed())
            .map(p -> new TreeItem<>(row(pc, app, role(pc, p, app), p.pid(), pc.values(p.pid()), at, null, 0))).toList());
        item.setExpanded(open.contains(app));
        item.expandedProperty().addListener((o, was, now) -> { if (now) open.add(app); else open.remove(app); });
        return item;
    }

    /// What the process does in its app; never just the app's name again, so that a process line is told from an app line.
    static String role(Pc pc, ProcessInfo p, String app) {
        var role = pc.read().roles().getOrDefault(p.pid(), p.name());
        return role.equals(app) ? p.name() : role;
    }

    static ListRow row(Pc pc, String app, String label, long pid, double[] v, int[] at, double[] most, double share) {
        var columns = pc.read().columns();
        return new ListRow(app, label, pid, List.of(), Arrays.stream(at).mapToObj(i -> columns.get(i).unit().cell(v[i])).toList(),
            IntStream.of(at).mapToObj(i -> most != null && v[i] > 0 && v[i] == most[i]).toList(), share);
    }

    static List<TreeItem<ListRow>> folders(List<Node> at, List<String> path, Folders folders, long disk, String typed, String open) {
        var wanted = typed.trim().toLowerCase();
        var largest = at.stream().mapToLong(Node::bytes).max().orElse(1);
        return at.stream().filter(n -> n.label().toLowerCase().contains(wanted)).map(n -> {
            var item = new TreeItem<>(folder(n, path, folders, disk, n.bytes() / (double) largest));
            var inside = new ArrayList<>(path);
            inside.add(n.label());
            item.getChildren().setAll(n.children().stream().map(k -> new TreeItem<>(folder(k, inside, folders, disk, 0))).toList());
            item.setExpanded(n.label().equals(open));
            return item;
        }).toList();
    }

    static ListRow folder(Node n, List<String> path, Folders folders, long disk, double share) {
        var steps = new ArrayList<>(path);
        steps.add(n.label());
        var files = folders.files(steps);
        var grown = folders.grown(steps);
        var gb = 1L << 30;
        return new ListRow("", n.label(), 0, List.copyOf(steps), List.of(
            n.bytes() < gb / 20 ? "" : String.format(Locale.ROOT, n.bytes() < 10 * gb ? "%.1f" : "%.0f", n.bytes() / (double) gb),
            String.format(Locale.ROOT, "%.1f%%", 100.0 * n.bytes() / Math.max(1, disk)), files < 0 ? "" : String.format(Locale.ROOT, "%,d", files),
            grown == null || Math.abs(grown) < gb / 20 ? "" : String.format(Locale.ROOT, "%+.1f", grown / (double) gb)), List.of(false, false, false, false), share);
    }
}
