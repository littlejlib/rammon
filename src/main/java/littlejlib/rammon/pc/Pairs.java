package littlejlib.rammon.pc;

import littlejlib.rammon.card.*;
import littlejlib.rammon.journal.*;
import littlejlib.rammon.picture.*;

import java.util.*;

import static littlejlib.rammon.card.Level.PLAIN;
import static littlejlib.rammon.pc.Unit.*;

/// Puts the pairs together: the PC, each graphics card, the system disk, with the card's own limits for every colour.
final class Pairs {

    static final int WHOLE = 10_000;

    static List<Pair> of(Reading r, Map<String, List<ProcessInfo>> apps) {
        var s = r.vitals().sensors();
        var t = s.thermal();
        var out = new ArrayList<>(List.of(new Pair("PC", t.processorC(), CardModel.processor(t.processorC()), processor(r, apps), ram(r))));
        var cards = r.vitals().graphics().adapters();
        for (var i = 0; i < cards.size(); i++) out.add(card(r, apps, cards, i));
        s.volumes().stream().filter(Vitals::system).findFirst().ifPresent(d ->
            out.add(new Pair("Disk " + d.root(), t.diskC(), CardModel.disk(t.diskC()), traffic(r, apps), space(r, d))));
        return List.copyOf(out);
    }

    static Meter processor(Reading r, Map<String, List<ProcessInfo>> apps) {
        var s = r.vitals().sensors();
        var busy = Math.max(0, s.cpu()) / 10.0;
        var parts = new ArrayList<>(apps(r, apps, Figures.CPU));
        var rest = PERCENT.count(busy) - parts.stream().mapToLong(Node::bytes).sum();
        if (rest >= PERCENT.count(0.5)) parts.add(Node.leaf("Windows interrupts", rest, Kind.WINDOWS, ""));
        var mhz = s.thermal().fastestMhz() > 0 ? s.thermal().fastestMhz() : s.mhz();
        return new Meter(Figures.CPU, "CPU", "CPU", busy, PLAIN, text("%.1f of %.1f GHz", mhz / 1000.0, s.maxMhz() / 1000.0), text("%.1f GHz", mhz / 1000.0),
            sorted(parts), Node.leaf("Idle", WHOLE - PERCENT.count(busy), Kind.FREE, ""), PERCENT, Figures.CPU);
    }

    /// The picture's tree without its top step: every app a block of its own, and what Windows keeps of files as one.
    static Meter ram(Reading r) {
        var parts = new ArrayList<Node>();
        var cached = new ArrayList<Node>();
        var free = Node.leaf("Free", 0, Kind.FREE, "");
        for (var n : r.ramTree().children()) switch (n.kind()) {
            case APPS -> parts.addAll(n.children());
            case WINDOWS -> parts.add(new Node("Windows", n.bytes(), n.kind(), n.note(), n.children()));
            case SHARED -> parts.add(new Node("Shared by apps", n.bytes(), n.kind(), n.note(), n.children()));
            case CACHE -> cached.add(n);
            case FREE -> free = n;
            default -> { }
        }
        if (!cached.isEmpty()) parts.add(Node.group("Cached files", Kind.CACHE, "given back as soon as an app needs the RAM", cached));
        var p = r.ram().percent();
        var left = MEMORY.amount(r.ram().available()) + " free";
        return new Meter(Figures.RAM, "RAM", "RAM", p, Level.of(p, Headroom.RAM_CAREFUL, Headroom.RAM_NO), left, left, sorted(parts), free, MEMORY, Figures.RAM);
    }

    static Pair card(Reading r, Map<String, List<ProcessInfo>> apps, List<GpuAdapter> cards, int at) {
        var a = cards.get(at);
        var g = a.sensors();
        var t = r.vitals().sensors().thermal();
        var name = Cards.brand(a);
        var id = Cards.id(cards, at);
        var builtIn = CardModel.builtIn(a, t);
        var busy = r.vitals().graphics().adapterPercent().getOrDefault(a.luid(), 0.0);
        var note = (g.milliWatts() < 0 ? "" : text("%.0f W", g.milliWatts() / 1000.0)) + (g.slowedBy().isEmpty() ? "" : ", slowed by " + g.slowedBy());
        var load = new Meter(Figures.load(id), "Load", name + " load", busy, PLAIN, note, note.split(",")[0], sorted(apps(r, apps, Figures.load(id))),
            Node.leaf("Idle", WHOLE - PERCENT.count(busy), Kind.FREE, ""), PERCENT, Figures.load(id));
        var known = g.memoryTotal() > 0 && g.memoryFree() >= 0;
        var used = known ? 100 - 100.0 * g.memoryFree() / g.memoryTotal() : 0;
        var parts = new ArrayList<>(apps(r, apps, Figures.memory(id)));
        var rest = known ? g.memoryTotal() - g.memoryFree() - parts.stream().mapToLong(Node::bytes).sum() : 0;
        if (rest > 0) parts.add(Node.leaf("Windows and driver", rest, Kind.WINDOWS, ""));
        var left = known ? MEMORY.amount(g.memoryFree()) + " free" : "size not known";
        var memory = new Meter(Figures.memory(id), "Memory", name + " memory", used, builtIn || !known ? PLAIN : CardModel.memory((int) Math.round(used)),
            left + (builtIn ? ", borrows RAM" : ""), left, sorted(parts), Node.leaf("Free", known ? g.memoryFree() : 0, Kind.FREE, ""), MEMORY, Figures.memory(id));
        return new Pair(name, a.tempC(), CardModel.graphics(a, t), load, memory);
    }

    static Meter traffic(Reading r, Map<String, List<ProcessInfo>> apps) {
        var parts = sorted(apps(r, apps, Figures.DISK));
        var all = RATE.amount(parts.stream().mapToLong(Node::bytes).sum());
        return new Meter(Figures.DISK, "Busy", "Disk: who reads and writes", Math.max(0, r.vitals().diskLoad()), PLAIN, all + " now", all, parts, null, RATE, Figures.DISK);
    }

    static Meter space(Reading r, Volume d) {
        var taken = d.total() - d.free();
        var used = 100.0 * taken / Math.max(1, d.total());
        var parts = new ArrayList<>(r.folders());
        var rest = taken - parts.stream().mapToLong(Node::bytes).sum();
        if (parts.isEmpty()) parts.add(Node.leaf("Used, not scanned yet", taken, Kind.APPS, ""));
        else if (rest > taken / 100) parts.add(Node.leaf("Not in the scan", rest, Kind.RESERVED, "grown since, or not readable without elevation"));
        var left = SPACE.amount(d.free()) + " free";
        return new Meter(Figures.SPACE, "Space", "Disk space", used, CardModel.diskSpace((int) Math.round(used)), left, left, sorted(parts),
            Node.leaf("Free", d.free(), Kind.FREE, ""), SPACE, Figures.DISK);
    }

    /// One block for each app that uses the figure, made of its processes.
    static List<Node> apps(Reading r, Map<String, List<ProcessInfo>> apps, String column) {
        var at = r.columns().stream().map(Column::id).toList().indexOf(column);
        var unit = r.columns().get(at).unit();
        var out = new ArrayList<Node>();
        apps.forEach((app, ps) -> {
            var parts = ps.stream().map(p -> Node.leaf(app + " " + p.pid(), unit.count(r.values().getOrDefault(p.pid(), new double[at + 1])[at]), Kind.APPS, ""))
                .filter(n -> n.bytes() > 0).toList();
            var sum = parts.stream().mapToLong(Node::bytes).sum();
            if (sum > 0) out.add(parts.size() == 1 ? Node.leaf(app, sum, Kind.APPS, "") : Node.group(app, Kind.APPS, "", parts));
        });
        return out;
    }

    static List<Node> sorted(List<Node> nodes) {
        return nodes.stream().filter(n -> n.bytes() > 0).sorted(Comparator.comparingLong(Node::bytes).reversed()).toList();
    }

    static String text(String format, Object... values) { return String.format(Locale.ROOT, format, values); }
}
