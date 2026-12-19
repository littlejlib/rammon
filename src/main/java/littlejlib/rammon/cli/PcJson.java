package littlejlib.rammon.cli;

import littlejlib.rammon.card.Level;
import littlejlib.rammon.journal.ProcessInfo;
import littlejlib.rammon.pc.*;
import littlejlib.rammon.picture.Node;

import java.util.*;

import static littlejlib.rammon.cli.Json.map;

/// The same as `PcText` for programs. Every name says its unit; null means not known or not a matter of too much.
final class PcJson {

    static String all(Pc pc, int top) {
        var head = head(pc);
        head.put("pairs", pc.pairs().stream().map(p -> map("name", p.name(), "tempC", p.celsius() < 0 ? null : p.celsius(), "heat", p.celsius() < 0 ? null : level(p.heat()),
            "load", meter(p.load(), top), "memory", meter(p.memory(), top))).toList());
        head.put("apps", PcPick.biggest(pc, pc.columnsFor(null), top).stream().map(a -> app(pc, a)).toList());
        return Json.of(head);
    }

    static String focus(Pc pc, Meter m, int top) {
        var head = head(pc);
        head.put("figure", meter(m, top));
        if (m.id().equals(Figures.SPACE)) head.put("scannedAt", pc.read().scanned() == null ? null : pc.read().scanned().toString());
        else head.put("apps", PcPick.by(pc, m.column(), top).stream().map(a -> app(pc, a)).toList());
        return Json.of(head);
    }

    static String app(Pc pc, String app, int top) {
        var head = head(pc);
        head.putAll(app(pc, app));
        head.put("processList", pc.apps().get(app).stream().sorted(Comparator.comparingLong(ProcessInfo::privateWorkingSet).reversed()).limit(top).map(p -> {
            var one = map("pid", p.pid(), "name", p.name(), "role", pc.read().roles().getOrDefault(p.pid(), p.name()), "startedAt", p.started().toString());
            one.putAll(figures(pc, pc.values(p.pid())));
            return one;
        }).toList());
        return Json.of(head);
    }

    static Map<String, Object> head(Pc pc) {
        var r = pc.room();
        return map("at", pc.read().at().toString(), "heavyWork", map("processor", Now.word(r.cpuWork()), "graphics", Now.word(r.gpuWork()), "reasons", r.reasons()));
    }

    static Map<String, Object> meter(Meter m, int top) {
        return map("id", m.id(), "name", m.name(), "percent", Cpu.round(m.percent()), "level", level(m.level()), "note", m.note(),
            "free", m.free() == null || m.unit() == Unit.PERCENT ? null : m.free().bytes(), "usedBy", m.biggest(top).map(n -> part(m.unit(), n)).toList());
    }

    static Map<String, Object> part(Unit unit, Node n) { return map("name", n.label(), "kind", n.kind().name().toLowerCase(Locale.ROOT), suffix(unit), amount(unit, unit == Unit.PERCENT ? n.bytes() / 100.0 : n.bytes())); }

    static Map<String, Object> app(Pc pc, String app) {
        var out = map("app", app, "processes", pc.apps().get(app).size());
        out.putAll(figures(pc, pc.sum(pc.apps().get(app))));
        return out;
    }

    /// `cpuPercent`, `nvidiaMemoryBytes`, `diskBytesPerSecond`.
    static Map<String, Object> figures(Pc pc, double[] v) {
        var out = new LinkedHashMap<String, Object>();
        for (var i = 0; i < v.length; i++) {
            var c = pc.read().columns().get(i);
            if (c.id().equals(Figures.MINUTE)) continue;
            var name = new StringBuilder();
            for (var word : c.id().split("[.-]")) name.append(name.isEmpty() ? word : Character.toUpperCase(word.charAt(0)) + word.substring(1));
            var unit = suffix(c.unit());
            out.put(name + unit.substring(0, 1).toUpperCase(Locale.ROOT) + unit.substring(1), amount(c.unit(), v[i]));
        }
        return out;
    }

    static String suffix(Unit u) { return u == Unit.PERCENT ? "percent" : u == Unit.RATE ? "bytesPerSecond" : "bytes"; }

    static Object amount(Unit u, double v) { return u == Unit.PERCENT ? (Object) Cpu.round(v) : (Object) Math.round(v); }

    static String level(Level l) { return l == Level.PLAIN ? null : l.name().toLowerCase(Locale.ROOT); }
}
