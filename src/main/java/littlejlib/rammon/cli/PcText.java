package littlejlib.rammon.cli;

import littlejlib.rammon.card.Level;
import littlejlib.rammon.journal.*;
import littlejlib.rammon.pc.*;

import java.time.Duration;
import java.util.*;
import java.util.stream.Collectors;

/// The whole PC, one figure, or one app, as plain text for a person or an agent.
final class PcText {

    static final int NAME = 26, WHO = 4;

    static String all(Pc pc, int top) {
        var out = new ArrayList<>(List.of(work(pc)));
        for (var p : pc.pairs()) {
            out.add(String.format("%-9s %5s  %s", p.name(), p.celsius() < 0 ? "" : p.celsius() + " C", meter(p.load())));
            out.add(" ".repeat(17) + meter(p.memory()));
        }
        var columns = pc.columnsFor(null);
        out.add("");
        out.add("The " + top + " biggest users of every figure, by RAM:");
        out.addAll(table(pc, columns, PcPick.biggest(pc, columns, top)));
        out.add("");
        out.add("One figure: rammon focus " + Names.ids(pc) + "    One app: rammon app <name>    For programs: --json");
        return String.join("\n", out);
    }

    static String focus(Pc pc, Meter m, int top) {
        var out = new ArrayList<>(List.of(m.name() + ": " + head(m)));
        m.biggest(top).forEach(n -> out.add(String.format("  %10s  %s%s", m.unit().amount(n.bytes()), n.label(), n.children().isEmpty() || m.id().equals(Figures.SPACE) ? ""
            : "  (" + n.children().stream().limit(3).map(k -> k.label().replace(" \u00d7", " x") + " " + m.unit().amount(k.bytes())).collect(Collectors.joining(", ")) + (n.children().size() > 3 ? ", ..." : "") + ")")));
        if (m.free() != null) out.add(String.format("  %10s  %s", m.unit().amount(m.free().bytes()), m.free().label()));
        if (m.id().equals(Figures.SPACE)) {
            out.add(scanned(pc) + " Deeper: rammon disk map <folder>    Who reads and writes: rammon focus disk.load");
            return String.join("\n", out);
        }
        out.add("");
        out.addAll(table(pc, PcPick.without(pc.columnsFor(m.id()), Figures.MINUTE), PcPick.by(pc, m.column(), top)));
        return String.join("\n", out);
    }

    static String app(Pc pc, String app, int top) {
        var ps = pc.apps().get(app);
        var sum = pc.sum(ps);
        var out = new ArrayList<>(List.of(app + ", " + ps.size() + (ps.size() == 1 ? " process" : " processes")));
        for (var i = 0; i < sum.length; i++) {
            var c = pc.read().columns().get(i);
            if (!c.id().equals(Figures.MINUTE) && c.unit().shows(sum[i])) out.add(String.format("  %-18s %s", c.id(), c.unit().amount(c.unit().count(sum[i]))));
        }
        out.add("");
        var columns = PcPick.without(pc.columnsFor(null), "");
        out.add(heads(pc, columns, "PID  ROLE"));
        ps.stream().sorted(Comparator.comparingLong(ProcessInfo::privateWorkingSet).reversed()).limit(top)
            .forEach(p -> out.add(line(pc, columns, p.pid() + "  " + pc.read().roles().getOrDefault(p.pid(), p.name()), pc.values(p.pid()))));
        if (ps.size() > top) out.add("... and " + (ps.size() - top) + " more: --top " + ps.size());
        return String.join("\n", out);
    }

    static String work(Pc pc) {
        var r = pc.room();
        return "Heavy work: processor " + Now.word(r.cpuWork()) + ", graphics " + Now.word(r.gpuWork()) + (r.reasons().isEmpty() ? "" : " (" + String.join("; ", r.reasons()) + ")");
    }

    static String head(Meter m) { return String.format(Locale.ROOT, "%.0f%%%s%s", m.percent(), m.note().isEmpty() ? "" : ", " + m.note(), word(m.level())); }

    static String word(Level l) { return l == Level.CAREFUL ? ", CAREFUL" : l == Level.TOO_MUCH ? ", TOO MUCH" : ""; }

    static String meter(Meter m) {
        var who = m.biggest(WHO).map(n -> n.label() + " " + m.unit().amount(n.bytes())).collect(Collectors.joining(", "));
        return m.title() + " " + head(m) + (who.isEmpty() ? "" : ": " + who);
    }

    static String scanned(Pc pc) {
        var at = pc.read().scanned();
        if (at == null) return "The disk was never scanned: rammon disk scan C:\\";
        var age = Duration.between(at, pc.read().at());
        return "From the scan " + (age.toDays() > 1 ? age.toDays() + " days" : age.toHours() > 0 ? age.toHours() + " hours" : age.toMinutes() + " minutes") + " ago.";
    }

    static List<String> table(Pc pc, List<String> columns, List<String> apps) {
        var out = new ArrayList<>(List.of(heads(pc, columns, "APP (processes)")));
        for (var a : apps) out.add(line(pc, columns, a + " (" + pc.apps().get(a).size() + ")", pc.sum(pc.apps().get(a))));
        return out;
    }

    static String heads(Pc pc, List<String> columns, String first) {
        return String.format("%-" + NAME + "s", first) + columns.stream().map(id -> String.format(" %11s", heading(pc.column(id)))).collect(Collectors.joining());
    }

    /// `cpu %`, `nvidia GB`: the group matters, because two cards have the same headings.
    static String heading(Column c) {
        var dot = c.id().indexOf('.');
        return (dot < 0 ? c.id() : c.id().substring(0, dot)) + " " + c.unit().word;
    }

    static String line(Pc pc, List<String> columns, String first, double[] v) {
        return String.format("%-" + NAME + "s", first.length() > NAME ? first.substring(0, NAME - 1) + "~" : first)
            + columns.stream().map(id -> String.format(" %11s", pc.column(id).unit().cell(v[pc.at(id)]))).collect(Collectors.joining());
    }
}
