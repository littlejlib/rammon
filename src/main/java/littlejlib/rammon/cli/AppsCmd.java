package littlejlib.rammon.cli;

import littlejlib.rammon.cleanup.TrimMarks;
import littlejlib.rammon.pc.*;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static littlejlib.rammon.cli.Json.map;

/// `rammon apps [<expression>]`: the matching apps with every figure in one table, as text or JSON.
final class AppsCmd {

    static final int NAME = 30;
    static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault());

    record Col(String group, String head, java.util.function.Function<AppRow, String> cell) {}

    static final int UNFILTERED = 15;

    /// The exit code: 2 for an expression that is not one, 3 when nothing matches.
    static int run(List<String> rest, int top, boolean json, java.util.function.Supplier<Pc> read) {
        if (rest.size() > 1) return PcCmd.fail(2, "One expression, in quotes: rammon apps \"whatsapp|telegram\"");
        var expression = rest.isEmpty() ? null : rest.getFirst();
        AppFilter filter = null;
        try { if (expression != null) filter = AppFilter.of(expression); }
        catch (java.util.regex.PatternSyntaxException e) {
            return PcCmd.fail(2, "Not a regular expression: " + expression + "  (" + e.getDescription() + " near position " + Math.max(0, e.getIndex()) + ")");
        }
        var pc = read.get();
        var table = AppTable.of(pc, filter, TrimMarks.since(TrimMarks.file(), pc.read().at().minus(AppTable.LATELY)));
        var shown = top >= 0 ? top : filter == null ? UNFILTERED : -1;
        System.out.println(json ? json(pc, table, expression, filter != null, shown) : table.rows().isEmpty()
            ? unmatched(table).orElse("nothing matches: " + expression) + "\nSee the names with: rammon apps --top 100" : text(pc, table, filter != null, shown));
        return table.rows().isEmpty() ? 3 : 0;
    }

    static String text(Pc pc, AppTable t, boolean filtered, int top) {
        var out = new ArrayList<String>();
        unmatched(t).ifPresent(out::add);
        var shown = top < 0 || top >= t.rows().size() ? t.rows() : t.rows().subList(0, top);
        var columns = columns(pc);
        var name = Math.max(14, Math.min(NAME, shown.stream().mapToInt(r -> r.app().length()).max().orElse(0)));
        var widths = columns.stream().map(c -> Math.max(c.head().length(),
            java.util.stream.Stream.concat(shown.stream(), java.util.stream.Stream.of(t.sum())).mapToInt(r -> c.cell().apply(r).length()).max().orElse(0))).toList();
        out.add(groups(columns, widths, name));
        out.add(line(name, "APP", widths, columns.stream().map(Col::head).toList()));
        shown.forEach(r -> out.add(line(name, r.app(), widths, columns.stream().map(c -> c.cell().apply(r)).toList())
            + (r.trimmed() == null ? "" : "  trimmed by rammon " + CLOCK.format(r.trimmed()) + ", RAM reads low")));
        if (filtered) out.add(line(name, t.sum().app(), widths, columns.stream().map(c -> c.head().equals("+SHARED") || c.head().equals("RUNNING") ? "" : c.cell().apply(t.sum())).toList()));
        out.add("");
        out.add(shown.size() + " of " + t.of() + " apps, by RAM." + (shown.size() < t.rows().size() ? " All of them: --top " + t.rows().size() : ""));
        out.add(AppTable.EXPLAINED);
        out.add("Windows does not say how much of each app is compressed; the compressed store of all apps holds " + Unit.MEMORY.amount(t.compressedStore()) + " of RAM.");
        out.add("Memory in GB. +SHARED is RAM with what is shared, counted in every process that holds it. -BOR is RAM a graphics card borrowed.");
        return String.join("\n", out);
    }

    static Optional<String> unmatched(AppTable t) {
        return t.unmatched().isEmpty() ? Optional.empty() : Optional.of("nothing matches: " + t.unmatched().stream()
            .map(u -> t.near().containsKey(u) ? u + " (did you mean " + t.near().get(u) + "?)" : u).collect(Collectors.joining(", ")));
    }

    static List<Col> columns(Pc pc) {
        var out = new ArrayList<>(List.of(
            new Col("", "PROCS", r -> Integer.toString(r.processes())),
            new Col("", "RUNNING", r -> time(r.runningSeconds())),
            figure(pc, "memory, GB", "RAM", Figures.RAM),
            new Col("memory, GB", "+SHARED", r -> gb(r.workingSet())),
            figure(pc, "memory, GB", "COMMITTED", Figures.COMMITTED),
            new Col("memory, GB", "NOT-IN-RAM", r -> gb(r.notInRam()))));
        var cards = pc.cards().stream().map(c -> c.memory().id().substring(0, c.memory().id().indexOf('.'))).toList();
        for (var c : cards) {
            out.add(figure(pc, "graphics memory, GB", letters(c), Figures.memory(c)));
            out.add(figure(pc, "graphics memory, GB", letters(c) + "-BOR", Figures.borrowed(c)));
        }
        out.add(figure(pc, "load %", "CPU", Figures.CPU));
        cards.forEach(c -> out.add(figure(pc, "load %", letters(c), Figures.load(c))));
        out.add(figure(pc, "disk", "MB/s", Figures.DISK));
        return out;
    }

    static String letters(String card) { return card.startsWith("nvidia") ? "NVD" + card.substring(6) : card.toUpperCase(Locale.ROOT); }

    static Col figure(Pc pc, String group, String head, String id) {
        var at = pc.at(id);
        var unit = pc.column(id).unit();
        return new Col(group, head, r -> unit.shows(r.values()[at]) ? unit.cell(r.values()[at]) : "-");
    }

    static String gb(long bytes) { return Unit.MEMORY.shows(bytes) ? Unit.MEMORY.cell(bytes) : "-"; }

    static String time(long s) {
        return s >= 86400 ? s / 86400 + "d " + s % 86400 / 3600 + "h" : s >= 3600 ? String.format("%dh%02dm", s / 3600, s % 3600 / 60) : s / 60 + "m";
    }

    static String line(int name, String first, List<Integer> widths, List<String> cells) {
        var out = new StringBuilder(String.format("%-" + name + "s", first.length() > name ? first.substring(0, name - 1) + "~" : first));
        for (var i = 0; i < cells.size(); i++) out.append(String.format("  %" + widths.get(i) + "s", cells.get(i)));
        return out.toString();
    }

    /// The word over each run of columns that belong together.
    static String groups(List<Col> columns, List<Integer> widths, int name) {
        var out = new StringBuilder(" ".repeat(name));
        for (var i = 0; i < columns.size(); ) {
            var group = columns.get(i).group();
            var room = -2;
            var j = i;
            for (; j < columns.size() && columns.get(j).group().equals(group); j++) room += widths.get(j) + 2;
            var word = group.length() > room ? group.substring(0, room) : group;
            out.append("  ").append(word).append(" ".repeat(room - word.length()));
            i = j;
        }
        return out.toString().stripTrailing();
    }

    static String json(Pc pc, AppTable t, String expression, boolean filtered, int top) {
        var shown = top < 0 || top >= t.rows().size() ? t.rows() : t.rows().subList(0, top);
        var out = map("at", pc.read().at().toString(), "filter", expression, "matched", t.rows().size(), "of", t.of(), "unmatched", t.unmatched(),
            "didYouMean", t.near(), "compressedStoreBytes", t.compressedStore(), "explanation", AppTable.EXPLAINED,
            "apps", shown.stream().map(r -> app(pc, r)).toList());
        if (filtered) {
            var sum = app(pc, t.sum());
            List.of("app", "runningSeconds", "workingSetBytes", "trimmedByRammonAt").forEach(sum::remove);
            out.put("sum", sum);
        }
        return Json.of(out);
    }

    static Map<String, Object> app(Pc pc, AppRow r) {
        var out = map("app", r.app(), "processes", r.processes(), "runningSeconds", r.runningSeconds(), "workingSetBytes", r.workingSet(),
            "notInRamBytes", r.notInRam(), "trimmedByRammonAt", r.trimmed() == null ? null : r.trimmed().toString());
        out.putAll(PcJson.figures(pc, r.values()));
        return out;
    }
}
